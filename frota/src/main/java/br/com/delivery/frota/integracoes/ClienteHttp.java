package br.com.delivery.frota.integracoes;

import br.com.delivery.frota.config.CorrelationIdFilter;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.MDC;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Configuração comum das chamadas HTTP para os serviços da Identidade (Equipe 1). */
final class ClienteHttp {

    private ClienteHttp() {
    }

    /** RNF / regra 7.3: toda chamada externa tem tempo limite de conexão e de leitura. */
    static RestClient.Builder comTimeouts(Duration conexao, Duration leitura) {
        HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(conexao)
            .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(leitura);
        return RestClient.builder().requestFactory(fabrica);
    }

    /** Repassa o X-Correlation-Id da requisição atual, para a chamada aparecer ligada nos logs. */
    static String correlationId() {
        String id = MDC.get(CorrelationIdFilter.MDC_KEY);
        return id == null ? "" : id;
    }
}
