package br.com.delivery.despacho.clients;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class TrackingClient {

    private static final Logger log = LoggerFactory.getLogger(TrackingClient.class);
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

        try {
            log.info("[despacho] -> tracking POST /api/v1/rastreios despacho={}", despachoId);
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
            log.info("[despacho] <- tracking 201 rastreio criado despacho={}", despachoId);

        } catch (RestClientException e) {
            log.warn("[despacho] xx tracking falhou, despacho {} segue sem rastreio: {}",
                despachoId, e.getMessage());
        }
    }
}
