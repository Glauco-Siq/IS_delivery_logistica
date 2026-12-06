package br.com.delivery.despacho.clients;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

/**
 * Os tempos limite vêm de services.http.timeout-conexao e services.http.timeout-leitura
 * (HTTP_TIMEOUT_CONEXAO e HTTP_TIMEOUT_LEITURA): no Render a leitura precisa esperar o serviço
 * gratuito acordar.
 */
@SpringBootTest(properties = {
    "services.http.timeout-conexao=5s",
    "services.http.timeout-leitura=60s"
})
class TemposLimiteConfiguraveisTest {

    @Autowired
    private FrotaClient frotaClient;

    @Autowired
    private TrackingClient trackingClient;

    private static JdkClientHttpRequestFactory fabricaDe(Object cliente) {
        RestClient restClient = (RestClient) ReflectionTestUtils.getField(cliente, "restClient");
        return (JdkClientHttpRequestFactory) ReflectionTestUtils.getField(restClient, "clientRequestFactory");
    }

    private static void assertTempos(JdkClientHttpRequestFactory fabrica, Duration conexao, Duration leitura) {
        HttpClient http = (HttpClient) ReflectionTestUtils.getField(fabrica, "httpClient");
        assertThat(http.connectTimeout()).contains(conexao);
        assertThat(ReflectionTestUtils.getField(fabrica, "readTimeout")).isEqualTo(leitura);
    }

    @Test
    void frotaEUsamOsTemposDaConfiguracao() {
        assertTempos(fabricaDe(frotaClient), Duration.ofSeconds(5), Duration.ofSeconds(60));
        assertTempos(fabricaDe(trackingClient), Duration.ofSeconds(5), Duration.ofSeconds(60));
    }

    @Test
    void semConfiguracaoValemOsPadroes() {
        assertTempos(fabricaDe(new FrotaClient("http://frota.teste")), Duration.ofSeconds(3), Duration.ofSeconds(10));
        assertTempos(fabricaDe(new TrackingClient("http://tracking.teste")), Duration.ofSeconds(3), Duration.ofSeconds(10));
    }
}
