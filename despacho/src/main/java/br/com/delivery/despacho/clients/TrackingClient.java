package br.com.delivery.despacho.clients;

import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TrackingClient {

    private final RestClient restClient;

    public TrackingClient(@Value("${services.tracking.url:http://localhost:8011}") String baseUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(TimeoutsHttp.fabrica())
            .requestInterceptor(new LogChamadasHttp("Tracking"))
            .build();
    }

    public void criarRastreio(UUID despachoId, UUID pedidoId, UUID entregadorId) {
        String cid = MDC.get("correlationId");
        String correlationId = cid != null ? cid : UUID.randomUUID().toString();

        restClient.post()
            .uri("/api/v1/rastreios")
            .header("X-Correlation-Id", correlationId)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(
                "despachoId", despachoId,
                "pedidoId", pedidoId,
                "entregadorId", entregadorId
            ))
            .retrieve()
            .toBodilessEntity();
    }
}
