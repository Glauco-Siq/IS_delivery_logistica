package br.com.delivery.despacho.clients;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.delivery.despacho.exceptions.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class FrotaClient {

    private static final Logger log = LoggerFactory.getLogger(FrotaClient.class);

    private final RestClient restClient;

    @Autowired
    public FrotaClient(@Value("${services.frota.url:http://localhost:8010}") String baseUrl,
                       @Value("${services.http.timeout-conexao:3s}") Duration timeoutConexao,
                       @Value("${services.http.timeout-leitura:10s}") Duration timeoutLeitura) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(TimeoutsHttp.fabrica(timeoutConexao, timeoutLeitura))
            .requestInterceptor(new LogChamadasHttp("Frota"))
            .build();
    }

    /** Com os tempos limite padrão: 3 s para conectar e 10 s para responder. */
    public FrotaClient(String baseUrl) {
        this(baseUrl, TimeoutsHttp.CONEXAO, TimeoutsHttp.LEITURA);
    }

    public record EntregadorFrotaDTO(UUID id, String nome, String status) {}

    public List<EntregadorFrotaDTO> listarDisponiveis() {
        String correlationId = obterCorrelationId();
        try {
            List<EntregadorFrotaDTO> resposta = restClient.get()
                .uri("/api/v1/entregadores?status=DISPONIVEL")
                .header("X-Correlation-Id", correlationId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

            log.info("Despacho: a Frota tem {} entregador(es) disponivel(is)", resposta != null ? resposta.size() : 0);
            return resposta != null ? resposta : Collections.emptyList();

        } catch (ResourceAccessException e) {
            throw new BusinessException("Frota indisponível no momento", HttpStatus.SERVICE_UNAVAILABLE);
        }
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
                .body("\"" + novoStatus + "\"")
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

    /**
     * Nome do entregador para a tela de acompanhamento. Devolve {@code null} se a Frota
     * não encontrar o entregador ou não responder: o rastreio continua sem o nome.
     */
    public String buscarNomeEntregador(UUID entregadorId, String authorization) {
        try {
            Map<String, Object> entregador = restClient.get()
                .uri("/api/v1/entregadores/{id}", entregadorId)
                .header("X-Correlation-Id", obterCorrelationId())
                .headers(h -> {
                    if (authorization != null && !authorization.isBlank()) {
                        h.set("Authorization", authorization);
                    }
                })
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            Object nome = entregador != null ? entregador.get("nome") : null;
            return nome != null ? nome.toString() : null;
        } catch (RestClientException e) {
            return null;
        }
    }

    private String obterCorrelationId() {
        String cid = MDC.get("correlationId");
        return cid != null ? cid : UUID.randomUUID().toString();
    }
}
