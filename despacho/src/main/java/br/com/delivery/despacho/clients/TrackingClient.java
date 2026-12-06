package br.com.delivery.despacho.clients;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class TrackingClient {

    private static final Logger log = LoggerFactory.getLogger(TrackingClient.class);

    private final RestClient restClient;

    /** Última posição conhecida do entregador em um despacho. */
    public record Posicao(double latitude, double longitude, Instant registradoEm) {}

    @Autowired
    public TrackingClient(@Value("${services.tracking.url:http://localhost:8011}") String baseUrl,
                          @Value("${services.http.timeout-conexao:3s}") Duration timeoutConexao,
                          @Value("${services.http.timeout-leitura:10s}") Duration timeoutLeitura) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(TimeoutsHttp.fabrica(timeoutConexao, timeoutLeitura))
            .requestInterceptor(new LogChamadasHttp("Tracking"))
            .build();
    }

    /** Com os tempos limite padrão: 3 s para conectar e 10 s para responder. */
    public TrackingClient(String baseUrl) {
        this(baseUrl, TimeoutsHttp.CONEXAO, TimeoutsHttp.LEITURA);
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
                    "despachoId", despachoId,
                    "pedidoId", pedidoId,
                    "entregadorId", entregadorId
                ))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Despacho {}: nao foi possivel avisar o Tracking ({}). A alocacao continua.",
                despachoId, e.getMessage());
        }
    }

    /**
     * Última posição registrada no Tracking ({@code GET /api/v1/entregas/{despachoId}/localizacao}).
     * Vazio se ainda não há posição (404) ou se o Tracking não responder.
     */
    public Optional<Posicao> ultimaPosicao(UUID despachoId, String authorization) {
        String cid = MDC.get("correlationId");
        try {
            Map<String, Object> corpo = restClient.get()
                .uri("/api/v1/entregas/{despachoId}/localizacao", despachoId)
                .header("X-Correlation-Id", cid != null ? cid : UUID.randomUUID().toString())
                .headers(h -> {
                    if (authorization != null && !authorization.isBlank()) {
                        h.set("Authorization", authorization);
                    }
                })
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            if (corpo == null || !(corpo.get("latitude") instanceof Number lat)
                || !(corpo.get("longitude") instanceof Number lng)) {
                return Optional.empty();
            }
            Instant registradoEm = null;
            if (corpo.get("registradoEm") instanceof String texto) {
                try {
                    registradoEm = Instant.parse(texto);
                } catch (RuntimeException e) {
                    registradoEm = null;
                }
            }
            return Optional.of(new Posicao(lat.doubleValue(), lng.doubleValue(), registradoEm));
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }
}
