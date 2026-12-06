package br.com.delivery.despacho.clients;

import java.io.IOException;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Escreve no console cada chamada que o Despacho faz a outro serviço da Logística, com o
 * resultado e o tempo. É a prova de integração pedida no RNF-06 ("Despacho consultando API de
 * Frota"); o correlationId é o mesmo que a Frota e o Tracking recebem no header.
 */
public class LogChamadasHttp implements ClientHttpRequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger(LogChamadasHttp.class);
    private static final String HEADER_CORRELATION_ID = "X-Correlation-Id";

    private final String servico;

    public LogChamadasHttp(String servico) {
        this.servico = servico;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
        throws IOException {
        String chamada = request.getMethod() + " " + caminho(request.getURI());
        String correlationId = request.getHeaders().getFirst(HEADER_CORRELATION_ID);
        log.info("Despacho consultando API de {}: {} [correlationId={}]", servico, chamada, correlationId);
        long inicio = System.currentTimeMillis();
        try {
            ClientHttpResponse resposta = execution.execute(request, body);
            int status = resposta.getStatusCode().value();
            long ms = System.currentTimeMillis() - inicio;
            if (status >= 500) {
                log.warn("Despacho: {} respondeu {} em {} ms ({}) [correlationId={}]", servico, status, ms, chamada,
                    correlationId);
            } else {
                log.info("Despacho: {} respondeu {} em {} ms ({}) [correlationId={}]", servico, status, ms, chamada,
                    correlationId);
            }
            return resposta;
        } catch (IOException semResposta) {
            log.warn("Despacho: {} nao respondeu apos {} ms ({}): {} [correlationId={}]", servico,
                System.currentTimeMillis() - inicio, chamada, descrever(semResposta), correlationId);
            throw semResposta;
        }
    }

    /** Algumas falhas de conexão vêm sem mensagem; o nome da exceção já diz o que houve. */
    private static String descrever(IOException erro) {
        return erro.getMessage() == null ? erro.getClass().getSimpleName() : erro.getMessage();
    }

    private static String caminho(URI uri) {
        return uri.getRawQuery() == null ? uri.getRawPath() : uri.getRawPath() + "?" + uri.getRawQuery();
    }
}
