package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class NotificacoesClientTest {

    private static final String URL_TOKENS = "http://localhost:8001/tokens";
    private static final String URL_EVENTOS = "http://localhost:8014/v1/eventos";
    private static final String TOKEN_JSON = "{\"access_token\": \"token-de-teste\", \"token_type\": \"bearer\"}";

    private MockRestServiceServer server;

    private NotificacoesClient criarCliente(boolean habilitado) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        NotificacoesClient cliente = new NotificacoesClient("http://localhost:8014", "http://localhost:8001", habilitado);
        ReflectionTestUtils.setField(cliente, "restClient", builder.build());
        return cliente;
    }

    @AfterEach
    void limparMdc() {
        MDC.clear();
    }

    @Test
    void devePublicarEntregaConcluidaNoFormatoDaEquipe5() {
        NotificacoesClient cliente = criarCliente(true);
        UUID entregadorId = UUID.randomUUID();

        server.expect(requestTo(URL_TOKENS))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.papel").value("entregador"))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(TOKEN_JSON));
        server.expect(requestTo(URL_EVENTOS))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer token-de-teste"))
            .andExpect(jsonPath("$.tipo").value("entrega.concluida"))
            .andExpect(jsonPath("$.versao").value(1))
            .andExpect(jsonPath("$.mensagem_id").exists())
            .andExpect(jsonPath("$.ocorrido_em").exists())
            .andExpect(jsonPath("$.dados.pedido_id").value("ped-1"))
            .andExpect(jsonPath("$.dados.cliente_id").value("cliente-1"))
            .andExpect(jsonPath("$.dados.entregador_id").value(entregadorId.toString()))
            .andExpect(jsonPath("$.dados.concluida_em").value("2026-12-05T20:30:00Z"))
            .andRespond(withStatus(HttpStatus.ACCEPTED));

        boolean enviado = cliente.publicarEntregaConcluida(
            "ped-1", "cliente-1", entregadorId, Instant.parse("2026-12-05T20:30:00.123Z"));

        assertTrue(enviado);
        server.verify();
    }

    @Test
    void deveUsarOCorrelationIdDaRequisicaoAtual() {
        NotificacoesClient cliente = criarCliente(true);
        MDC.put("correlationId", "cid-demo");

        server.expect(requestTo(URL_TOKENS))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(TOKEN_JSON));
        server.expect(requestTo(URL_EVENTOS))
            .andExpect(header("X-Correlation-ID", "cid-demo"))
            .andExpect(jsonPath("$.correlation_id").value("cid-demo"))
            .andRespond(withStatus(HttpStatus.ACCEPTED));

        assertTrue(cliente.publicarEntregaConcluida("ped-1", "cliente-1", UUID.randomUUID(), Instant.now()));
        server.verify();
    }

    @Test
    void naoDeveEnviarSemClienteId() {
        NotificacoesClient cliente = criarCliente(true);

        assertFalse(cliente.publicarEntregaConcluida("ped-1", null, UUID.randomUUID(), Instant.now()));
        assertFalse(cliente.publicarEntregaConcluida("ped-1", "  ", UUID.randomUUID(), Instant.now()));
        server.verify();
    }

    @Test
    void naoDeveEnviarQuandoDesabilitado() {
        NotificacoesClient cliente = criarCliente(false);

        assertFalse(cliente.publicarEntregaConcluida("ped-1", "cliente-1", UUID.randomUUID(), Instant.now()));
        server.verify();
    }

    @Test
    void naoDeveFalharQuandoNotificacoesEstiverFora() {
        NotificacoesClient cliente = criarCliente(true);

        server.expect(requestTo(URL_TOKENS))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(TOKEN_JSON));
        server.expect(requestTo(URL_EVENTOS))
            .andRespond(withServerError());

        assertFalse(cliente.publicarEntregaConcluida("ped-1", "cliente-1", UUID.randomUUID(), Instant.now()));
        server.verify();
    }

    @Test
    void naoDeveFalharQuandoIdentidadeNaoDevolverToken() {
        NotificacoesClient cliente = criarCliente(true);

        server.expect(requestTo(URL_TOKENS))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{}"));

        assertFalse(cliente.publicarEntregaConcluida("ped-1", "cliente-1", UUID.randomUUID(), Instant.now()));
        server.verify();
    }
}
