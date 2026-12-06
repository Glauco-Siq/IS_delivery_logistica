package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TrackingClientTest {

    private static final String URL_RASTREIOS = "http://localhost:8011/api/v1/rastreios";

    private TrackingClient trackingClient;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8011");
        server = MockRestServiceServer.bindTo(builder).build();
        trackingClient = new TrackingClient("http://localhost:8011");
        ReflectionTestUtils.setField(trackingClient, "restClient", builder.build());
    }

    @AfterEach
    void limparMdc() {
        MDC.clear();
    }

    @Test
    void deveCriarRastreioEnviandoOsIdsEmCamelCase() {
        // O Tracking (RastreioRequest) le despachoId, pedidoId e entregadorId
        UUID despachoId = UUID.randomUUID();
        String pedidoId = "ped-123";
        UUID entregadorId = UUID.randomUUID();

        server.expect(requestTo(URL_RASTREIOS))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.despachoId").value(despachoId.toString()))
            .andExpect(jsonPath("$.pedidoId").value(pedidoId))
            .andExpect(jsonPath("$.entregadorId").value(entregadorId.toString()))
            .andRespond(withStatus(HttpStatus.CREATED));

        trackingClient.criarRastreio(despachoId, pedidoId, entregadorId);

        server.verify();
    }

    @Test
    void deveRepassarOCorrelationIdDaRequisicaoAtual() {
        MDC.put("correlationId", "cid-teste-123");

        server.expect(requestTo(URL_RASTREIOS))
            .andExpect(header("X-Correlation-Id", "cid-teste-123"))
            .andRespond(withStatus(HttpStatus.CREATED));

        trackingClient.criarRastreio(UUID.randomUUID(), "ped-1", UUID.randomUUID());

        server.verify();
    }

    @Test
    void deveGerarCorrelationIdQuandoNaoHaNenhumNaRequisicao() {
        server.expect(requestTo(URL_RASTREIOS))
            .andExpect(request -> {
                String cid = request.getHeaders().getFirst("X-Correlation-Id");
                assertNotNull(cid);
                assertDoesNotThrow(() -> UUID.fromString(cid));
            })
            .andRespond(withStatus(HttpStatus.CREATED));

        trackingClient.criarRastreio(UUID.randomUUID(), "ped-1", UUID.randomUUID());

        server.verify();
    }

    @Test
    void naoDeveDerrubarAAlocacaoQuandoTrackingEstiverFora() {
        server.expect(requestTo(URL_RASTREIOS))
            .andRespond(withServerError());

        assertDoesNotThrow(() ->
            trackingClient.criarRastreio(UUID.randomUUID(), "ped-1", UUID.randomUUID())
        );
        server.verify();
    }

    @Test
    void naoDeveDerrubarAAlocacaoQuandoTrackingNaoResponder() {
        server.expect(requestTo(URL_RASTREIOS))
            .andRespond(request -> { throw new IOException("Connection refused"); });

        assertDoesNotThrow(() ->
            trackingClient.criarRastreio(UUID.randomUUID(), "ped-1", UUID.randomUUID())
        );
        server.verify();
    }

    @Test
    void naoDeveDerrubarAAlocacaoQuandoTrackingNaoTiverARota() {
        server.expect(requestTo(URL_RASTREIOS))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertDoesNotThrow(() ->
            trackingClient.criarRastreio(UUID.randomUUID(), "ped-1", UUID.randomUUID())
        );
        server.verify();
    }

    @Test
    void deveLerAUltimaPosicaoDoTracking() {
        UUID despachoId = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8011/api/v1/entregas/" + despachoId + "/localizacao"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("Authorization", "Bearer abc"))
            .andRespond(withSuccess("""
                {"id": "%s", "despachoId": "%s", "latitude": -8.887, "longitude": -36.489,
                 "registradoEm": "2026-12-05T20:00:00Z"}
                """.formatted(UUID.randomUUID(), despachoId), MediaType.APPLICATION_JSON));

        Optional<TrackingClient.Posicao> posicao = trackingClient.ultimaPosicao(despachoId, "Bearer abc");

        assertTrue(posicao.isPresent());
        assertEquals(-8.887, posicao.get().latitude());
        assertEquals(-36.489, posicao.get().longitude());
        assertEquals(Instant.parse("2026-12-05T20:00:00Z"), posicao.get().registradoEm());
        server.verify();
    }

    @Test
    void semPosicaoNoTrackingDevolveVazio() {
        UUID despachoId = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8011/api/v1/entregas/" + despachoId + "/localizacao"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertTrue(trackingClient.ultimaPosicao(despachoId, null).isEmpty());
        server.verify();
    }
}
