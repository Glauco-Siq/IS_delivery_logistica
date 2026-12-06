package br.com.delivery.frota.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.config.CorrelationIdFilter;
import br.com.delivery.frota.entities.Entregador;
import br.com.delivery.frota.exceptions.AcessoNegadoException;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import br.com.delivery.frota.exceptions.TokenInvalidoException;
import br.com.delivery.frota.integracoes.DadosEntregadorIdentidade;
import br.com.delivery.frota.integracoes.PerfisClient;
import br.com.delivery.frota.integracoes.RbacClient;
import br.com.delivery.frota.repositories.EntregadorRepository;
import br.com.delivery.frota.seguranca.UsuarioAutenticado;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Frota com token obrigatório (FROTA_EXIGIR_TOKEN=true), como combinado com a Identidade:
 * validação online no RBAC, papéis e importação do entregador pelo Perfis (M2M).
 * RBAC e Perfis são simulados; o contrato HTTP deles é testado em RbacClientTest e PerfisClientTest.
 */
@SpringBootTest(properties = "frota.seguranca.exigir-token=true")
@AutoConfigureMockMvc
class FrotaSegurancaIntegracaoTest {

    private static final String URL = "/api/v1/entregadores";
    private static final String TOKEN_ADMIN = "Bearer token-admin";
    private static final String TOKEN_ENTREGADOR = "Bearer token-entregador";
    private static final String TOKEN_CLIENTE = "Bearer token-cliente";

    private final UUID idEntregador = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntregadorRepository repository;

    @MockitoBean
    private RbacClient rbacClient;

    @MockitoBean
    private PerfisClient perfisClient;

    @BeforeEach
    void preparar() {
        repository.deleteAll();
        when(rbacClient.validar(TOKEN_ADMIN))
            .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), "ADMIN", List.of()));
        when(rbacClient.validar(TOKEN_ENTREGADOR))
            .thenReturn(new UsuarioAutenticado(idEntregador, "ENTREGADOR", List.of()));
        when(rbacClient.validar(TOKEN_CLIENTE))
            .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), "CLIENTE", List.of()));
    }

    private void existeNaIdentidade() {
        when(perfisClient.buscarEntregador(idEntregador)).thenReturn(Optional.of(new DadosEntregadorIdentidade(
            idEntregador, "Nome do entregador", "87999990000", "moto", "ABC1D23", "2026-12-05T12:00:00Z")));
    }

    private UUID existenteNaFrota(String telefone, StatusEntregador status) {
        Entregador e = new Entregador();
        e.setNome("Entregador " + telefone);
        e.setTelefone(telefone);
        e.setTipoVeiculo("moto");
        e.setStatusEntregador(status);
        return repository.save(e).getId();
    }

    @Test
    void semTokenDevolve401NoFormatoPadrao() throws Exception {
        mockMvc.perform(get(URL))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists(CorrelationIdFilter.HEADER))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("Bearer")));
        verify(rbacClient, never()).validar(any());
    }

    @Test
    void saudeESwaggerContinuamPublicos() throws Exception {
        mockMvc.perform(get("/saude")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme").value("bearer"));
    }

    @Test
    void headerQueNaoEhBearerDevolve401SemChamarORbac() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Basic dXN1YXJpbzpzZW5oYQ=="))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.erro").value(true));
        mockMvc.perform(get(URL).header("Authorization", "Bearer   "))
            .andExpect(status().isUnauthorized());
        verify(rbacClient, never()).validar(any());
    }

    @Test
    void tokenRecusadoPeloRbacDevolve401() throws Exception {
        when(rbacClient.validar("Bearer vencido")).thenThrow(new TokenInvalidoException("Token invalido, expirado ou revogado"));

        mockMvc.perform(get(URL).header("Authorization", "Bearer vencido"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.mensagem").value("Token invalido, expirado ou revogado"));
    }

    @Test
    void rbacNegandoAcessoDevolve403() throws Exception {
        when(rbacClient.validar("Bearer bloqueado")).thenThrow(new AcessoNegadoException("Acesso negado pelo RBAC"));

        mockMvc.perform(get(URL).header("Authorization", "Bearer bloqueado"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.mensagem").value("Acesso negado pelo RBAC"));
    }

    @Test
    void rbacForaDoArDevolve503() throws Exception {
        when(rbacClient.validar("Bearer qualquer"))
            .thenThrow(new ServicoIndisponivelException("Servico de autorizacao (RBAC) indisponivel. Tente novamente em instantes."));

        mockMvc.perform(get(URL).header("Authorization", "Bearer qualquer"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("RBAC")));
    }

    @Test
    void adminListaECadastra() throws Exception {
        existenteNaFrota("81900000001", StatusEntregador.DISPONIVEL);

        mockMvc.perform(get(URL).param("status", "disponivel").header("Authorization", TOKEN_ADMIN))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(post(URL).header("Authorization", TOKEN_ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"Ana\", \"telefone\": \"81900000002\", \"veiculo\": \"moto\"}"))
            .andExpect(status().isCreated());
    }

    @Test
    void entregadorNaoListaNemAlteraDadosNemInativaPeloDelete() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", TOKEN_ENTREGADOR))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.erro").value(true));
        mockMvc.perform(put(URL + "/{id}", idEntregador).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"X\", \"telefone\": \"81900000009\", \"veiculo\": \"moto\"}"))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete(URL + "/{id}", idEntregador).header("Authorization", TOKEN_ENTREGADOR))
            .andExpect(status().isForbidden());
    }

    @Test
    void clienteNaoUsaAFrota() throws Exception {
        mockMvc.perform(get(URL + "/{id}", idEntregador).header("Authorization", TOKEN_CLIENTE))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("CLIENTE")));
        verify(perfisClient, never()).buscarEntregador(any());
    }

    /**
     * Fluxo combinado com a Identidade: o entregador loga no Front, chama a Frota com o próprio
     * token, a Frota valida no RBAC, usa o conta_id para buscar os dados no Perfis (M2M) e registra.
     */
    @Test
    void entregadorEntraNaFrotaPeloProprioTokenEFicaDisponivel() throws Exception {
        existeNaIdentidade();

        mockMvc.perform(get(URL + "/{id}", idEntregador).header("Authorization", TOKEN_ENTREGADOR))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(idEntregador.toString()))
            .andExpect(jsonPath("$.nome").value("Nome do entregador"))
            .andExpect(jsonPath("$.status").value("inativo"))
            .andExpect(jsonPath("$.criadoEm").value("2026-12-05T12:00:00Z"));

        mockMvc.perform(patch(URL + "/{id}/status", idEntregador).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"disponivel\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("disponivel"));

        mockMvc.perform(get(URL).param("status", "DISPONIVEL").header("Authorization", TOKEN_ADMIN))
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id").value(idEntregador.toString()));
        Entregador salvo = repository.findById(idEntregador).orElseThrow();
        assertThat(salvo.getCriadoEm()).isEqualTo(Instant.parse("2026-12-05T12:00:00Z"));
        assertThat(salvo.getCpf()).isNull();
    }

    @Test
    void primeiroPatchJaImportaOEntregador() throws Exception {
        existeNaIdentidade();

        mockMvc.perform(patch(URL + "/{id}/status", idEntregador).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"disponivel\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("disponivel"));
        assertThat(repository.existsById(idEntregador)).isTrue();
    }

    @Test
    void entregadorNaoSeColocaComoOcupadoNemMexeEmOutro() throws Exception {
        mockMvc.perform(patch(URL + "/{id}/status", idEntregador).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"ocupado\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("Despacho")));

        UUID outro = existenteNaFrota("81900000003", StatusEntregador.DISPONIVEL);
        mockMvc.perform(patch(URL + "/{id}/status", outro).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"inativo\"}"))
            .andExpect(status().isForbidden());
        assertThat(repository.findById(outro).orElseThrow().getStatusEntregador()).isEqualTo(StatusEntregador.DISPONIVEL);
    }

    @Test
    void entregadorQueNaoExisteNaIdentidadeDevolve404() throws Exception {
        when(perfisClient.buscarEntregador(idEntregador)).thenReturn(Optional.empty());

        mockMvc.perform(get(URL + "/{id}", idEntregador).header("Authorization", TOKEN_ENTREGADOR))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true));
        assertThat(repository.count()).isZero();
    }

    @Test
    void perfisForaDoArDevolve503() throws Exception {
        when(perfisClient.buscarEntregador(idEntregador))
            .thenThrow(new ServicoIndisponivelException("Servico de Perfis (Identidade) indisponivel. Tente novamente em instantes."));

        mockMvc.perform(patch(URL + "/{id}/status", idEntregador).header("Authorization", TOKEN_ENTREGADOR)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"disponivel\"}"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("Perfis")));
        assertThat(repository.count()).isZero();
    }
}
