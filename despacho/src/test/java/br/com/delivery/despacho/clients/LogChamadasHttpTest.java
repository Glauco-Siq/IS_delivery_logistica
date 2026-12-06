package br.com.delivery.despacho.clients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.delivery.despacho.exceptions.BusinessException;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** RNF-06: toda chamada do Despacho à Frota e ao Tracking aparece no console. */
@ExtendWith(OutputCaptureExtension.class)
class LogChamadasHttpTest {

    private static final String LISTA = "http://frota.teste/api/v1/entregadores?status=DISPONIVEL";

    private MockRestServiceServer frota;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
            .baseUrl("http://frota.teste")
            .requestInterceptor(new LogChamadasHttp("Frota"));
        frota = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    private void listar() {
        restClient.get().uri("/api/v1/entregadores?status=DISPONIVEL")
            .header("X-Correlation-Id", "cid-teste")
            .retrieve()
            .toBodilessEntity();
    }

    @Test
    void registraAChamadaEAResposta(CapturedOutput saida) {
        frota.expect(requestTo(LISTA)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        listar();

        assertThat(saida).contains(
            "Despacho consultando API de Frota: GET /api/v1/entregadores?status=DISPONIVEL [correlationId=cid-teste]",
            "Despacho: Frota respondeu 200 em");
    }

    @Test
    void erroDoServicoTambemApareceNoLog(CapturedOutput saida) {
        frota.expect(requestTo(LISTA)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(this::listar).isInstanceOf(RuntimeException.class);

        assertThat(saida).contains("WARN").contains("Despacho: Frota respondeu 503 em");
    }

    @Test
    void servicoForaDoArApareceNoLog(CapturedOutput saida) {
        frota.expect(requestTo(LISTA)).andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(this::listar).isInstanceOf(ResourceAccessException.class);

        assertThat(saida).contains("Despacho: Frota nao respondeu apos")
            .contains("(GET /api/v1/entregadores?status=DISPONIVEL): Connection refused");
    }

    @Test
    void falhaSemMensagemMostraOTipoDoErro(CapturedOutput saida) {
        frota.expect(requestTo(LISTA)).andRespond(withException(new java.net.ConnectException()));

        assertThatThrownBy(this::listar).isInstanceOf(ResourceAccessException.class);

        assertThat(saida).contains("(GET /api/v1/entregadores?status=DISPONIVEL): ConnectException [correlationId=cid-teste]");
    }

    @Test
    void chamadasTemTempoLimite() {
        JdkClientHttpRequestFactory fabrica = TimeoutsHttp.fabrica();
        HttpClient http = (HttpClient) ReflectionTestUtils.getField(fabrica, "httpClient");

        assertThat(http.connectTimeout()).contains(Duration.ofSeconds(3));
        assertThat(ReflectionTestUtils.getField(fabrica, "readTimeout")).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void frotaClientUsaOLog(CapturedOutput saida) {
        FrotaClient frotaClient = new FrotaClient("http://127.0.0.1:1");

        assertThatThrownBy(frotaClient::listarDisponiveis).isInstanceOf(BusinessException.class);

        assertThat(saida).contains("Despacho consultando API de Frota: GET /api/v1/entregadores?status=DISPONIVEL")
            .contains("Despacho: Frota nao respondeu");
    }

    @Test
    void trackingClientUsaOLog(CapturedOutput saida) {
        TrackingClient trackingClient = new TrackingClient("http://127.0.0.1:1");
        RestClient interno = (RestClient) ReflectionTestUtils.getField(trackingClient, "restClient");

        catchThrowable(() -> interno.get().uri("/api/v1/rastreios").retrieve().toBodilessEntity());

        assertThat(saida).contains("Despacho consultando API de Tracking: GET /api/v1/rastreios")
            .contains("Despacho: Tracking nao respondeu");
    }
}
