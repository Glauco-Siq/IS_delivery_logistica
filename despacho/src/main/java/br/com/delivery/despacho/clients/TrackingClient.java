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
            .build();
    }

    /**
     * Avisa o Tracking que o rastreio do despacho começou.
     *
     * <p>É "melhor esforço": o Tracking registra posições pelo id do despacho e não depende
     * deste aviso. Se ele estiver fora do ar (ou ainda não tiver a rota), a alocação continua,
     * em vez de falhar com 500 e deixar o entregador preso como ocupado na Frota.
     */
    public void criarRastreio(UUID despachoId, String pedidoId, UUID entregadorId) {
        String cid = MDC.get("correlationId");
        String correlationId = cid != null ? cid : UUID.randomUUID().toString();

        try {
            restClient.post()
                .uri("/api/v1/rastreios")
                .header("X-Correlation-Id", correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                    "despacho_id", despachoId,
                    "pedido_id", pedidoId,
                    "entregador_id", entregadorId
                ))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Despacho {}: nao foi possivel avisar o Tracking ({}). A alocacao continua.",
                despachoId, e.getMessage());
        }
    }
}
