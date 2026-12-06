package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TrackingClientTest {

    private TrackingClient trackingClient;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8011");
        server = MockRestServiceServer.bindTo(builder).build();
        trackingClient = new TrackingClient("http://localhost:8011");
        ReflectionTestUtils.setField(trackingClient, "restClient", builder.build());
    }

    @Test
    void deveEnviarRastreioEmCamelCase() {
        UUID despachoId = UUID.randomUUID();

        server.expect(requestTo("http://localhost:8011/api/v1/rastreios"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.despachoId").value(despachoId.toString()))
            .andRespond(withStatus(HttpStatus.CREATED));

        trackingClient.criarRastreio(despachoId, UUID.randomUUID(), UUID.randomUUID());
        server.verify();
    }

    @Test
    void naoDeveQuebrarQuandoTrackingResponderErro() {
        server.expect(requestTo("http://localhost:8011/api/v1/rastreios"))
            .andRespond(withServerError());

        assertDoesNotThrow(() ->
            trackingClient.criarRastreio(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void naoDeveQuebrarQuandoTrackingEstiverFora() {
        server.expect(requestTo("http://localhost:8011/api/v1/rastreios"))
            .andRespond(request -> { throw new IOException("Connection refused"); });

        assertDoesNotThrow(() ->
            trackingClient.criarRastreio(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
    }
}
