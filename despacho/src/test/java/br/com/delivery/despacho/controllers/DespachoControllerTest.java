package br.com.delivery.despacho.controllers;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.DTOs.RastreioResponseDTO;
import br.com.delivery.despacho.entities.StatusDespacho;
import br.com.delivery.despacho.exceptions.BusinessException;
import br.com.delivery.despacho.services.DespachoService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DespachoController.class)
@AutoConfigureMockMvc(addFilters = false)
class DespachoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DespachoService despachoService;

    @Test
    void deveRetornar200AoCalcularFrete() throws Exception {
        when(despachoService.calcularFrete(any())).thenReturn(new FreteResponseDTO(1840, 776));

        String body = """
            {
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "latitudeDestino": -8.8910,
              "longitudeDestino": -36.4820
            }
            """;

        mockMvc.perform(post("/api/v1/fretes/calcular")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.distanciaMetros").value(1840))
            .andExpect(jsonPath("$.freteCentavos").value(776));
    }

    @Test
    void freteAceitaEnderecosEmTextoEmSnakeCase() throws Exception {
        when(despachoService.calcularFrete(any())).thenReturn(new FreteResponseDTO(1840, 776));

        String body = """
            {
              "endereco_origem": "Rua da Loja, 100, Garanhuns",
              "endereco_destino": "Rua do Cliente, 120, Garanhuns"
            }
            """;

        mockMvc.perform(post("/api/v1/fretes/calcular")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.freteCentavos").value(776));

        verify(despachoService).calcularFrete(argThat(dto ->
            "Rua da Loja, 100, Garanhuns".equals(dto.enderecoOrigem())
                && "Rua do Cliente, 120, Garanhuns".equals(dto.enderecoDestino())
                && dto.latitudeDestino() == null));
    }

    @Test
    void despachoAceitaEnderecoDoClienteNoLugarDasCoordenadas() throws Exception {
        DespachoResponseDTO response = new DespachoResponseDTO(
            UUID.randomUUID(), "ped-end", UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), null
        );
        when(despachoService.alocarDespacho(any())).thenReturn(response);

        String body = """
            {
              "pedido_id": "ped-end",
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "endereco_destino": "Rua do Cliente, 120, Garanhuns"
            }
            """;

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.latitudeDestino").value(-8.8910));

        verify(despachoService).alocarDespacho(argThat(dto ->
            "Rua do Cliente, 120, Garanhuns".equals(dto.enderecoDestino()) && dto.latitudeDestino() == null));
    }

    @Test
    void enderecoMuitoLongoDa400() throws Exception {
        String body = """
            {
              "pedidoId": "ped-longo",
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "enderecoDestino": "%s"
            }
            """.formatted("a".repeat(301));

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(startsWith("enderecoDestino: ")));
    }

    @Test
    void deveRetornar201AoAlocarDespacho() throws Exception {
        UUID id = UUID.randomUUID();
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();

        DespachoResponseDTO response = new DespachoResponseDTO(
            id, pedidoId, entregadorId,
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), "cliente-1"
        );

        when(despachoService.alocarDespacho(any())).thenReturn(response);

        String body = """
            {
              "pedidoId": "%s",
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "latitudeDestino": -8.8910,
              "longitudeDestino": -36.4820
            }
            """.formatted(pedidoId);

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.status").value("alocado"));
    }

    @Test
    void deveRetornar200AoConsultarPorPedidoId() throws Exception {
        UUID id = UUID.randomUUID();
        String pedidoId = "ped-" + UUID.randomUUID();

        DespachoResponseDTO response = new DespachoResponseDTO(
            id, pedidoId, UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), "cliente-1"
        );

        when(despachoService.consultarPorPedidoId(pedidoId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/despachos")
                .param("pedido_id", pedidoId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pedidoId").value(pedidoId.toString()));
    }

    @Test
    void deveRetornar200AoCancelarDespacho() throws Exception {
        UUID id = UUID.randomUUID();
        DespachoResponseDTO response = new DespachoResponseDTO(
            id, "ped-" + UUID.randomUUID(), UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.CANCELADO,
            Instant.now(), Instant.now(), "cliente-1"
        );

        when(despachoService.cancelarDespacho(id)).thenReturn(response);

        mockMvc.perform(patch("/api/v1/despachos/{id}/cancelar", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("cancelado"));
    }

    @Test
    void deveRetornar404QuandoDespachoNaoExiste() throws Exception {
        UUID id = UUID.randomUUID();
        when(despachoService.consultarDespacho(id))
            .thenThrow(new BusinessException("Despacho não encontrado", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/v1/despachos/{id}", id))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Despacho não encontrado"));
    }

    @Test
    void deveRetornar400QuandoPayloadInvalido() throws Exception {
        String bodyInvalido = """
            {
              "pedidoId": null
            }
            """;

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(bodyInvalido))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void deveRetornar200AoConsultarDespachoPorId() throws Exception {
        UUID id = UUID.randomUUID();
        DespachoResponseDTO response = new DespachoResponseDTO(
            id, "ped-" + UUID.randomUUID(), UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), "cliente-1"
        );

        when(despachoService.consultarDespacho(id)).thenReturn(response);

        mockMvc.perform(get("/api/v1/despachos/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.distanciaMetros").value(1840))
            .andExpect(jsonPath("$.freteCentavos").value(776));
    }

    @Test
    void deveRetornar422QuandoNaoHaEntregadorDisponivel() throws Exception {
        when(despachoService.alocarDespacho(any()))
            .thenThrow(new BusinessException("Nenhum entregador disponível no momento", HttpStatus.UNPROCESSABLE_ENTITY));

        String body = """
            {
              "pedidoId": "%s",
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "latitudeDestino": -8.8910,
              "longitudeDestino": -36.4820
            }
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Nenhum entregador disponível no momento"));
    }

    @Test
    void deveRetornar409AoCancelarDespachoJaConcluido() throws Exception {
        UUID id = UUID.randomUUID();
        when(despachoService.cancelarDespacho(id))
            .thenThrow(new BusinessException("Não é possível cancelar um despacho já concluído ou cancelado", HttpStatus.CONFLICT));

        mockMvc.perform(patch("/api/v1/despachos/{id}/cancelar", id))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void deveInformarOCampoInvalidoNaMensagemDe400() throws Exception {
        String semPedidoId = """
            {
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "latitudeDestino": -8.8910,
              "longitudeDestino": -36.4820
            }
            """;

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(semPedidoId))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(startsWith("pedidoId: ")));
    }

    @Test
    void deveRetornar500SemExporDetalhesQuandoOcorreErroInesperado() throws Exception {
        UUID id = UUID.randomUUID();
        when(despachoService.consultarDespacho(id)).thenThrow(new IllegalStateException("banco fora do ar"));

        mockMvc.perform(get("/api/v1/despachos/{id}", id))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Erro interno no serviço de despacho"));
    }

    @Test
    void deveRetornar400QuandoJsonEstaMalformado() throws Exception {
        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pedidoId\": "))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("JSON inválido ou com valor não aceito"));
    }

    @Test
    void deveRetornar400QuandoFaltaOPedidoIdNaConsulta() throws Exception {
        mockMvc.perform(get("/api/v1/despachos"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Parâmetro obrigatório ausente: pedido_id"));
    }

    @Test
    void deveRetornar400QuandoIdDoDespachoNaoEhUuid() throws Exception {
        mockMvc.perform(get("/api/v1/despachos/{id}", "nao-e-uuid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Parâmetro inválido: id"));
    }

    @Test
    void deveAceitarIdsDePedidoEmTextoECamposEmSnakeCase() throws Exception {
        DespachoResponseDTO response = new DespachoResponseDTO(
            UUID.randomUUID(), "ped-lmn8x2", UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), "cliente-1"
        );
        when(despachoService.alocarDespacho(any())).thenReturn(response);

        String body = """
            {
              "pedido_id": "ped-lmn8x2",
              "cliente_id": "cliente-1",
              "latitudeOrigem": -8.8829,
              "longitudeOrigem": -36.4966,
              "latitudeDestino": -8.8910,
              "longitudeDestino": -36.4820
            }
            """;

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.pedidoId").value("ped-lmn8x2"))
            .andExpect(jsonPath("$.clienteId").value("cliente-1"));

        verify(despachoService).alocarDespacho(argThat(dto ->
            "ped-lmn8x2".equals(dto.pedidoId()) && "cliente-1".equals(dto.clienteId())));
    }

    @Test
    void deveRetornar200AoAtualizarStatus() throws Exception {
        UUID id = UUID.randomUUID();
        DespachoResponseDTO response = new DespachoResponseDTO(
            id, "ped-1", UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.EM_ROTA,
            Instant.now(), Instant.now(), "cliente-1"
        );
        when(despachoService.atualizarStatus(id, StatusDespacho.EM_ROTA)).thenReturn(response);

        mockMvc.perform(patch("/api/v1/despachos/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"em_rota\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("em_rota"));
    }

    @Test
    void deveRetornar400ParaStatusDesconhecido() throws Exception {
        mockMvc.perform(patch("/api/v1/despachos/{id}/status", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"voando\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void deveRetornar400QuandoStatusNaoEhInformado() throws Exception {
        mockMvc.perform(patch("/api/v1/despachos/{id}/status", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value(startsWith("status: ")));
    }

    @Test
    void deveRetornarORastreioPeloPedidoRepassandoOToken() throws Exception {
        RastreioResponseDTO rastreio = new RastreioResponseDTO(
            UUID.randomUUID(), "ped-1", StatusDespacho.EM_ROTA, "saiu_para_entrega",
            UUID.randomUUID(), "Carlos", -8.887, -36.489, Instant.parse("2026-12-05T20:00:00Z"),
            1840, 920, 0.5, 3
        );
        when(despachoService.rastrearPorPedido("ped-1", "Bearer abc")).thenReturn(rastreio);

        mockMvc.perform(get("/api/v1/despachos/rastreio")
                .param("pedido_id", "ped-1")
                .header("Authorization", "Bearer abc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entregadorNome").value("Carlos"))
            .andExpect(jsonPath("$.statusPedido").value("saiu_para_entrega"))
            .andExpect(jsonPath("$.progresso").value(0.5))
            .andExpect(jsonPath("$.etaMin").value(3));
    }

    @Test
    void entregaAtualDoEntregador() throws Exception {
        UUID id = UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        DespachoResponseDTO response = new DespachoResponseDTO(
            id, "ped-" + UUID.randomUUID(), entregadorId,
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.COLETADO,
            Instant.now(), Instant.now(), "cliente-1"
        );
        when(despachoService.consultarEntregaAtual(entregadorId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/despachos/atual").param("entregador_id", entregadorId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.status").value("coletado"));
    }

    @Test
    void entregadorLivreNaoTemEntregaAtual() throws Exception {
        UUID entregadorId = UUID.randomUUID();
        when(despachoService.consultarEntregaAtual(entregadorId)).thenThrow(
            new BusinessException(
                "Nenhuma entrega em andamento para este entregador", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/v1/despachos/atual").param("entregador_id", entregadorId.toString()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.mensagem").value("Nenhuma entrega em andamento para este entregador"));
    }

    @Test
    void entregaAtualSemEntregadorDa400() throws Exception {
        mockMvc.perform(get("/api/v1/despachos/atual"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensagem").value("Parâmetro obrigatório ausente: entregador_id"));
    }

    @Test
    void freteAceitaEnderecosEmTextoNoCorpo() throws Exception {
        when(despachoService.calcularFrete(any())).thenReturn(new FreteResponseDTO(1840, 776));

        String body = """
            {
              "enderecoOrigem": "Rua da Loja, 100, Centro, Garanhuns, PE",
              "endereco_destino": "Rua do Cliente, 50, Heliopolis, Garanhuns, PE"
            }
            """;

        mockMvc.perform(post("/api/v1/fretes/calcular")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.freteCentavos").value(776));

        verify(despachoService).calcularFrete(argThat(dto ->
            "Rua da Loja, 100, Centro, Garanhuns, PE".equals(dto.enderecoOrigem())
                && "Rua do Cliente, 50, Heliopolis, Garanhuns, PE".equals(dto.enderecoDestino())
                && dto.latitudeDestino() == null));
    }

    @Test
    void despachoAceitaEnderecosEmTextoNoCorpo() throws Exception {
        DespachoResponseDTO response = new DespachoResponseDTO(
            UUID.randomUUID(), "PED-1", UUID.randomUUID(),
            -8.8829, -36.4966, -8.8910, -36.4820,
            1840, 776, StatusDespacho.ALOCADO,
            Instant.now(), Instant.now(), "cliente-1"
        );
        when(despachoService.alocarDespacho(any())).thenReturn(response);

        String body = """
            {
              "pedidoId": "PED-1",
              "clienteId": "cliente-1",
              "enderecoOrigem": "Rua da Loja, 100, Centro, Garanhuns, PE",
              "enderecoDestino": "Rua do Cliente, 50, Heliopolis, Garanhuns, PE"
            }
            """;

        mockMvc.perform(post("/api/v1/despachos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("alocado"));

        verify(despachoService).alocarDespacho(argThat(dto ->
            "PED-1".equals(dto.pedidoId())
                && "Rua do Cliente, 50, Heliopolis, Garanhuns, PE".equals(dto.enderecoDestino())
                && dto.latitudeDestino() == null));
    }

    @Test
    void enderecoNaoLocalizadoDevolve422ComAMensagem() throws Exception {
        when(despachoService.calcularFrete(any()))
            .thenThrow(new BusinessException("Não foi possível localizar o endereço de destino", HttpStatus.UNPROCESSABLE_ENTITY));

        mockMvc.perform(post("/api/v1/fretes/calcular")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enderecoOrigem\": \"Rua A, 1\", \"enderecoDestino\": \"Rua que nao existe\"}"))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Não foi possível localizar o endereço de destino"));
    }

    @Test
    void aceitaORestauranteIdNoLugarDoEnderecoDaLoja() throws Exception {
        when(despachoService.calcularFrete(any())).thenReturn(new FreteResponseDTO(1840, 776));

        mockMvc.perform(post("/api/v1/fretes/calcular")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"restaurante_id\": \"7\", \"enderecoDestino\": \"Rua do Cliente, 50, Garanhuns, PE\"}"))
            .andExpect(status().isOk());

        verify(despachoService).calcularFrete(argThat(dto ->
            "7".equals(dto.restauranteId()) && dto.enderecoOrigem() == null));
    }
}
