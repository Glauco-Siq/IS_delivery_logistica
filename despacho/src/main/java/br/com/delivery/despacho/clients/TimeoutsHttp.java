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
 */
final class TimeoutsHttp {

    static final Duration CONEXAO = Duration.ofSeconds(3);
    static final Duration LEITURA = Duration.ofSeconds(10);

    private TimeoutsHttp() {
    }

    static JdkClientHttpRequestFactory fabrica() {
        HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(CONEXAO)
            .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(LEITURA);
        return fabrica;
    }
}
