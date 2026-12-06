package br.com.delivery.despacho.clients;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Publica eventos de entrega em Notificações (Equipe 5): {@code POST /v1/eventos}.
 *
 * <p>O token vem do serviço de Identidade (Equipe 1). Hoje é o mock deles
 * ({@code POST /tokens} com papel {@code entregador}); quando a Identidade real tiver uma
 * credencial de serviço, só o método {@link #obterToken()} muda.
 *
 * <p>É "melhor esforço": se Notificações ou Identidade estiverem fora do ar, a entrega
 * continua concluída e só fica um log de aviso.
 */
@Component
public class NotificacoesClient {

    private static final Logger log = LoggerFactory.getLogger(NotificacoesClient.class);

    private final RestClient restClient;
    private final String notificacoesUrl;
    private final String identidadeUrl;
    private final boolean habilitado;

    public NotificacoesClient(
        @Value("${services.notificacoes.url:http://localhost:8014}") String notificacoesUrl,
        @Value("${services.identidade.url:http://localhost:8001}") String identidadeUrl,
        @Value("${integracoes.notificacoes.habilitado:true}") boolean habilitado
    ) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(3));
        fabrica.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().requestFactory(fabrica).build();
        this.notificacoesUrl = notificacoesUrl;
        this.identidadeUrl = identidadeUrl;
        this.habilitado = habilitado;
    }

    /**
     * Publica {@code entrega.concluida}. Devolve {@code true} se Notificações aceitou o evento.
     * Sem clienteId o evento não é enviado, porque Notificações precisa dele para mandar o e-mail.
     */
    public boolean publicarEntregaConcluida(String pedidoId, String clienteId, UUID entregadorId, Instant concluidaEm) {
        if (!habilitado) {
            return false;
        }
        if (clienteId == null || clienteId.isBlank()) {
            log.warn("Pedido {}: entrega concluida sem cliente_id, evento para Notificacoes nao enviado", pedidoId);
            return false;
        }

        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("pedido_id", pedidoId);
        dados.put("cliente_id", clienteId);
        dados.put("entregador_id", entregadorId.toString());
        dados.put("concluida_em", concluidaEm.truncatedTo(ChronoUnit.SECONDS).toString());

        String cid = MDC.get("correlationId");
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("mensagem_id", UUID.randomUUID().toString());
        envelope.put("tipo", "entrega.concluida");
        envelope.put("versao", 1);
        envelope.put("ocorrido_em", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
        envelope.put("correlation_id", cid != null ? cid : "entrega-" + pedidoId);
        envelope.put("dados", dados);

        try {
            restClient.post()
                .uri(notificacoesUrl + "/v1/eventos")
                .header("Authorization", "Bearer " + obterToken())
                .header("X-Correlation-ID", String.valueOf(envelope.get("correlation_id")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(envelope)
                .retrieve()
                .toBodilessEntity();
            log.info("Pedido {}: evento entrega.concluida enviado para Notificacoes", pedidoId);
            return true;
        } catch (RestClientException | IllegalStateException e) {
            log.warn("Pedido {}: nao foi possivel avisar Notificacoes ({}). A entrega continua concluida.",
                pedidoId, e.getMessage());
            return false;
        }
    }

    private String obterToken() {
        Map<String, Object> resposta = restClient.post()
            .uri(identidadeUrl + "/tokens")
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("sub", "logistica-despacho", "papel", "entregador"))
            .retrieve()
            .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        if (resposta == null || resposta.get("access_token") == null) {
            throw new IllegalStateException("Identidade nao devolveu access_token");
        }
        return resposta.get("access_token").toString();
    }
}
