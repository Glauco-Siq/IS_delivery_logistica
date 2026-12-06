package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import br.com.delivery.despacho.clients.FrotaClient.EntregadorFrotaDTO;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;

import br.com.delivery.despacho.exceptions.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

class FrotaClientTest {

    private FrotaClient frotaClient;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8010");
        server = MockRestServiceServer.bindTo(builder).build();
        frotaClient = new FrotaClient("http://localhost:8010");
        ReflectionTestUtils.setField(frotaClient, "restClient", builder.build());
    }

    @Test
    void deveListarEntregadoresDisponiveis() {
        UUID id = UUID.randomUUID();
        String json = """
            [{"id": "%s", "nome": "Carlos", "status": "DISPONIVEL"}]
            """.formatted(id);

        server.expect(requestTo("http://localhost:8010/api/v1/entregadores?status=DISPONIVEL"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<EntregadorFrotaDTO> resultado = frotaClient.listarDisponiveis();

        assertEquals(1, resultado.size());
        assertEquals(id, resultado.getFirst().id());
        server.verify();
    }

    @Test
    void deveRetornarTrueAoAtualizarStatusComSucesso() {
        UUID id = UUID.randomUUID();

        server.expect(requestTo("http://localhost:8010/api/v1/entregadores/" + id + "/status"))
            .andExpect(method(HttpMethod.PATCH))
            .andExpect(content().json("\"OCUPADO\""))
            .andRespond(withNoContent());

        assertTrue(frotaClient.atualizarStatus(id, "OCUPADO"));
        server.verify();
    }

    @Test
    void deveRetornarFalseQuandoFrotaDevolver409Conflict() {
        UUID id = UUID.randomUUID();

        server.expect(requestTo("http://localhost:8010/api/v1/entregadores/" + id + "/status"))
            .andExpect(method(HttpMethod.PATCH))
            .andRespond(withStatus(HttpStatus.CONFLICT));

        assertFalse(frotaClient.atualizarStatus(id, "OCUPADO"));
        server.verify();
    }

    @AfterEach
    void limparMdc() {
        MDC.clear();
    }

    @Test
    void deveRetornarListaVaziaQuandoFrotaNaoDevolverCorpo() {
        server.expect(requestTo("http://localhost:8010/api/v1/entregadores?status=DISPONIVEL"))
            .andRespond(withNoContent());

        List<EntregadorFrotaDTO> resultado = frotaClient.listarDisponiveis();

        assertTrue(resultado.isEmpty());
        server.verify();
    }

    @Test
    void deveRepassarOCorrelationIdDaRequisicaoAtual() {
        MDC.put("correlationId", "cid-frota-1");

        server.expect(requestTo("http://localhost:8010/api/v1/entregadores?status=DISPONIVEL"))
            .andExpect(header("X-Correlation-Id", "cid-frota-1"))
            .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        frotaClient.listarDisponiveis();

        server.verify();
    }

    @Test
    void deveRepassarErroQuandoFrotaDevolverOutroStatus4xx() {
        UUID id = UUID.randomUUID();

        server.expect(requestTo("http://localhost:8010/api/v1/entregadores/" + id + "/status"))
            .andExpect(method(HttpMethod.PATCH))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        HttpClientErrorException erro = assertThrows(HttpClientErrorException.class, () ->
            frotaClient.atualizarStatus(id, "OCUPADO")
        );

        assertEquals(HttpStatus.NOT_FOUND, erro.getStatusCode());
        server.verify();
    }

    @Test
    void deveBuscarONomeDoEntregadorRepassandoOToken() {
        UUID id = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8010/api/v1/entregadores/" + id))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("Authorization", "Bearer abc"))
            .andRespond(withSuccess("{\"id\": \"" + id + "\", \"nome\": \"Carlos\", \"status\": \"ocupado\"}",
                MediaType.APPLICATION_JSON));

        assertEquals("Carlos", frotaClient.buscarNomeEntregador(id, "Bearer abc"));
        server.verify();
    }

    @Test
    void nomeDoEntregadorEhNuloQuandoFrotaNaoEncontra() {
        UUID id = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8010/api/v1/entregadores/" + id))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertNull(frotaClient.buscarNomeEntregador(id, null));
        server.verify();
    }
    @Test
    void deveLancar503QuandoFrotaNaoResponder() {
        server.expect(requestTo("http://localhost:8010/api/v1/entregadores?status=DISPONIVEL"))
            .andRespond(request -> { throw new java.io.IOException("Connection refused"); });

        BusinessException ex = assertThrows(BusinessException.class,
            () -> frotaClient.listarDisponiveis());

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

}
