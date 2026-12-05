package br.com.delivery.despacho.clients;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class FrotaClient {

    private final RestClient restClient;

    public FrotaClient(@Value("${services.frota.url:http://localhost:8010}") String baseUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .build();
    }

    public record EntregadorFrotaDTO(UUID id, String nome, String status) {}

    public List<EntregadorFrotaDTO> listarDisponiveis() {
        String correlationId = obterCorrelationId();
        List<EntregadorFrotaDTO> resposta = restClient.get()
            .uri("/api/v1/entregadores?status=DISPONIVEL")
            .header("X-Correlation-Id", correlationId)
            .retrieve()
            .body(new ParameterizedTypeReference<>() {});

        return resposta != null ? resposta : Collections.emptyList();
    }

    /**
     * Tenta atualizar o status do entregador na Frota.
     * Retorna true se conseguiu, ou false se a Frota devolveu 409 Conflict (concorrência).
     */
    public boolean atualizarStatus(UUID entregadorId, String novoStatus) {
        String correlationId = obterCorrelationId();
        try {
            restClient.patch()
                .uri("/api/v1/entregadores/{id}/status", entregadorId)
                .header("X-Correlation-Id", correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("status", novoStatus))
                .retrieve()
                .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.CONFLICT) {
                return false;
            }
            throw e;
        }
    }

    private String obterCorrelationId() {
        String cid = MDC.get("correlationId");
        return cid != null ? cid : UUID.randomUUID().toString();
    }
}
