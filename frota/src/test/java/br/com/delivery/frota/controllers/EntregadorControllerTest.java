package br.com.delivery.frota.controllers;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.config.CorrelationIdFilter;
import br.com.delivery.frota.config.SecurityConfig;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.exceptions.ConflitoEstadoException;
import br.com.delivery.frota.exceptions.RecursoNaoEncontradoException;
import br.com.delivery.frota.integracoes.RbacClient;
import br.com.delivery.frota.seguranca.ControleAcesso;
import br.com.delivery.frota.services.interfaces.EntregadorService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = EntregadorController.class)
@Import({SecurityConfig.class, ControleAcesso.class})
class EntregadorControllerTest {

    private static final String URL = "/api/v1/entregadores";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EntregadorService service;

    /** Sem header Authorization o RBAC não é chamado (modo sem token obrigatório, como o Despacho). */
    @MockitoBean
    private RbacClient rbacClient;

    private final UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private EntregadorResponse resposta(StatusEntregador status) {
        return new EntregadorResponse(id, "Carlos", "81999990000", "moto", null, status,
            Instant.parse("2026-11-24T14:30:00Z"));
    }

    @Test
    void registroComIdDoPerfisDevolve201ComLocation() throws Exception {
        when(service.cadastrarEntregador(any())).thenReturn(resposta(StatusEntregador.DISPONIVEL));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "nome": "Carlos", "telefone": "81999990000", "veiculo": "moto"}
                """.formatted(id)))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", URL + "/" + id))
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.status").value("disponivel"));

        verify(service).cadastrarEntregador(
            new EntregadorRequestDto(id, "Carlos", "81999990000", "moto", null, null));
    }

    @Test
    void registroAceitaTipoVeiculoComoAlias() throws Exception {
        when(service.cadastrarEntregador(any())).thenReturn(resposta(StatusEntregador.DISPONIVEL));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Carlos", "telefone": "81999990000", "tipoVeiculo": "bicicleta"}
                """))
            .andExpect(status().isCreated());

        verify(service).cadastrarEntregador(
            new EntregadorRequestDto(null, "Carlos", "81999990000", "bicicleta", null, null));
    }

    @Test
    void registroSemTelefoneDevolve400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Carlos", "veiculo": "moto"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(containsString("telefone")));

        verify(service, never()).cadastrarEntregador(any());
    }

    @Test
    void registroComIdQueNaoEhUuidDevolve400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "42", "nome": "Carlos", "telefone": "81999990000", "veiculo": "moto"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true));

        verify(service, never()).cadastrarEntregador(any());
    }

    @Test
    void registroDuplicadoDevolve409() throws Exception {
        when(service.cadastrarEntregador(any()))
            .thenThrow(new ConflitoEstadoException("Ja existe um entregador registrado com este id."));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "nome": "Carlos", "telefone": "81999990000", "veiculo": "moto"}
                """.formatted(id)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.mensagem").value("Ja existe um entregador registrado com este id."));
    }

    @Test
    void listaSemFiltroComJsonNoFormatoDoRequisito() throws Exception {
        when(service.listarEntregadoresPorStatus(null)).thenReturn(List.of(resposta(StatusEntregador.DISPONIVEL)));

        mockMvc.perform(get(URL))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id").value(id.toString()))
            .andExpect(jsonPath("$[0].nome").value("Carlos"))
            .andExpect(jsonPath("$[0].veiculo").value("moto"))
            .andExpect(jsonPath("$[0].status").value("disponivel"))
            .andExpect(jsonPath("$[0].criadoEm").value("2026-11-24T14:30:00Z"))
            .andExpect(jsonPath("$[0].cpf").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"disponivel", "DISPONIVEL", "Disponivel"})
    void filtroDeStatusIgnoraCaixa(String valor) throws Exception {
        when(service.listarEntregadoresPorStatus(StatusEntregador.DISPONIVEL))
            .thenReturn(List.of(resposta(StatusEntregador.DISPONIVEL)));

        mockMvc.perform(get(URL).param("status", valor))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("disponivel"));
    }

    @Test
    void filtroDeStatusVazioListaTodos() throws Exception {
        when(service.listarEntregadoresPorStatus(null)).thenReturn(List.of());

        mockMvc.perform(get(URL).param("status", ""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void filtroDeStatusInexistenteDevolve400ComValoresAceitos() throws Exception {
        mockMvc.perform(get(URL).param("status", "ferias"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value(containsString("disponivel, ocupado, inativo")));
    }

    @Test
    void consultaPorId() throws Exception {
        when(service.consultarEntregador(id)).thenReturn(resposta(StatusEntregador.OCUPADO));

        mockMvc.perform(get(URL + "/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ocupado"));
    }

    @Test
    void consultaDeIdInexistenteDevolve404Padronizado() throws Exception {
        when(service.consultarEntregador(id)).thenThrow(new RecursoNaoEncontradoException("Entregador nao encontrado."));

        mockMvc.perform(get(URL + "/{id}", id))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Entregador nao encontrado."));
    }

    @Test
    void idQueNaoEhUuidDevolve400() throws Exception {
        mockMvc.perform(get(URL + "/abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value("Parametro 'id' invalido"));
    }

    @Test
    void atualizaAceitandoVeiculoOuTipoVeiculo() throws Exception {
        when(service.atualizarDadosEntregador(eq(id), any())).thenReturn(resposta(StatusEntregador.DISPONIVEL));

        mockMvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Carlos", "telefone": "81999990000", "tipoVeiculo": "bicicleta"}
                """))
            .andExpect(status().isOk());

        verify(service).atualizarDadosEntregador(id, new EntregadorAtualizacaoDto("Carlos", "81999990000", "bicicleta", null));
    }

    @Test
    void atualizacaoSemNomeDevolve400() throws Exception {
        mockMvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": " ", "telefone": "81999990000", "veiculo": "moto"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(containsString("nome")));

        verify(service, never()).atualizarDadosEntregador(any(), any());
    }

    @Test
    void atualizacaoComTelefoneDuplicadoDevolve409() throws Exception {
        when(service.atualizarDadosEntregador(eq(id), any()))
            .thenThrow(new ConflitoEstadoException("Ja existe outro entregador cadastrado com o telefone informado."));

        mockMvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Carlos", "telefone": "81911112222", "veiculo": "moto"}
                """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void alteraStatusComCorpoEmObjeto() throws Exception {
        when(service.alterarStatusEntregador(id, StatusEntregador.OCUPADO)).thenReturn(resposta(StatusEntregador.OCUPADO));

        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"ocupado\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ocupado"));
    }

    /** Formato enviado hoje pelo FrotaClient do Despacho: string JSON pura e em maiúsculas. */
    @Test
    void alteraStatusComCorpoEmTextoPuroComoODespacho() throws Exception {
        when(service.alterarStatusEntregador(id, StatusEntregador.OCUPADO)).thenReturn(resposta(StatusEntregador.OCUPADO));

        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("\"OCUPADO\""))
            .andExpect(status().isOk());

        verify(service).alterarStatusEntregador(id, StatusEntregador.OCUPADO);
    }

    @Test
    void alteraStatusSemStatusDevolve400() throws Exception {
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(containsString("status")));
    }

    @Test
    void alteraStatusComValorInexistenteDevolve400() throws Exception {
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"ferias\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(containsString("Status invalido")));
    }

    @Test
    void jsonMalformadoDevolve400() throws Exception {
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("{status"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value("Requisicao invalida ou JSON malformado"));
    }

    @Test
    void transicaoProibidaDevolve409ParaODespachoTentarOProximo() throws Exception {
        when(service.alterarStatusEntregador(id, StatusEntregador.OCUPADO))
            .thenThrow(new ConflitoEstadoException("Entregador ja esta ocupado com outra entrega."));

        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("\"OCUPADO\""))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.mensagem").value("Entregador ja esta ocupado com outra entrega."));
    }

    @Test
    void deleteInativaEDevolve204() throws Exception {
        mockMvc.perform(delete(URL + "/{id}", id))
            .andExpect(status().isNoContent());

        verify(service).removerEntregador(id);
    }

    @Test
    void deleteDeEntregadorEmEntregaDevolve409() throws Exception {
        doThrow(new ConflitoEstadoException("em entrega")).when(service).removerEntregador(id);

        mockMvc.perform(delete(URL + "/{id}", id))
            .andExpect(status().isConflict());
    }

    @Test
    void metodoNaoSuportadoDevolve405() throws Exception {
        mockMvc.perform(patch(URL))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void contentTypeNaoSuportadoDevolve415() throws Exception {
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.TEXT_PLAIN).content("ocupado"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void rotaInexistenteDevolve404EmVezDe500() throws Exception {
        mockMvc.perform(get("/api/v1/nao-existe"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void erroInesperadoDevolve500Padronizado() throws Exception {
        when(service.consultarEntregador(id)).thenThrow(new IllegalStateException("boom"));

        mockMvc.perform(get(URL + "/{id}", id))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.mensagem").value("Erro interno no servidor"));
    }

    @Test
    void repassaOCorrelationIdRecebido() throws Exception {
        when(service.listarEntregadoresPorStatus(null)).thenReturn(List.of());

        mockMvc.perform(get(URL).header(CorrelationIdFilter.HEADER, "abc-123"))
            .andExpect(header().string(CorrelationIdFilter.HEADER, "abc-123"));
    }

    @Test
    void geraCorrelationIdQuandoNaoRecebe() throws Exception {
        when(service.listarEntregadoresPorStatus(null)).thenReturn(List.of());

        mockMvc.perform(get(URL).param("status", ""))
            .andExpect(header().exists(CorrelationIdFilter.HEADER));
    }
}
