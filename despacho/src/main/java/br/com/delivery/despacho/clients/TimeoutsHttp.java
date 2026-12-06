package br.com.delivery.despacho.clients;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;

/**
 * Tempo limite das chamadas do Despacho à Frota e ao Tracking (seção 7.3 do documento:
 * "cada chamada externa deve ter tempo limite").
 *
 * <p>Sem isso, com a Frota parada, o Despacho ficava ~40 s tentando conectar no IP antigo do
 * container (o Java guarda o DNS por 30 s) antes de responder o 503.
 *
 * <p>Os valores padrão (3 s para conectar, 10 s para responder) podem ser trocados com
 * HTTP_TIMEOUT_CONEXAO e HTTP_TIMEOUT_LEITURA. No Render, por exemplo, um serviço gratuito parado
 * há 15 min demora para acordar, e a leitura precisa esperar mais.
 */
final class TimeoutsHttp {

    static final Duration CONEXAO = Duration.ofSeconds(3);
    static final Duration LEITURA = Duration.ofSeconds(10);

    private TimeoutsHttp() {
    }

    static JdkClientHttpRequestFactory fabrica() {
        return fabrica(CONEXAO, LEITURA);
    }

    static JdkClientHttpRequestFactory fabrica(Duration conexao, Duration leitura) {
        HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(conexao)
            .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(leitura);
        return fabrica;
    }
}
