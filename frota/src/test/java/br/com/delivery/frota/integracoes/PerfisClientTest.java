package br.com.delivery.frota.integracoes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.delivery.frota.config.CorrelationIdFilter;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PerfisClientTest {

    private static final String AUTH = "http://auth.teste";
    private static final String PERFIS = "http://perfis.teste";
    private static final String TOKEN_URL = AUTH + "/v1/oauth/tokens";
    private static final UUID ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
    private static final String ENTREGADOR_URL = PERFIS + "/v1/integracoes/logistica/entregadores/" + ID;
    private static final String BASIC = "Basic " + Base64.getEncoder()
        .encodeToString("logistica_frota:segredo".getBytes(StandardCharsets.UTF_8));

    private static final String CORPO_ENTREGADOR = """
        {"id": "3fa85f64-5717-4562-b3fc-2c963f66afa6", "nome": "Nome do entregador",
         "telefone": "87999990000", "veiculo": "moto", "placa": "ABC1D23",
         "criadoEm": "2026-12-05T12:00:00Z", "campoNovo": "ignorado"}
        """;

    private MockRestServiceServer servidor;
    private PerfisClient client;

    @BeforeEach
    void setUp() {
        client = novoCliente("segredo");
    }

    @AfterEach
    void limparMdc() {
        MDC.clear();
    }

    private PerfisClient novoCliente(String segredo) {
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        return new PerfisClient(builder, AUTH, PERFIS, "logistica_frota", segredo, PERFIS,
            "entregadores:ler_integracao");
    }

    private void esperaToken(String token, int expiraEmSegundos) {
        servidor.expect(once(), requestTo(TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", BASIC))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().formDataContains(Map.of(
                "grant_type", "client_credentials",
                "resource", PERFIS,
                "scope", "entregadores:ler_integracao")))
            .andRespond(withSuccess("""
                {"access_token": "%s", "token_type": "Bearer", "expires_in": %d, "scope": "entregadores:ler_integracao"}
                """.formatted(token, expiraEmSegundos), MediaType.APPLICATION_JSON));
    }

    @Test
    void obtemTokenM2MEConsultaOEntregador() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "pedido-42");
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("Authorization", "Bearer tok-1"))
            .andExpect(header(CorrelationIdFilter.HEADER, "pedido-42"))
            .andRespond(withSuccess(CORPO_ENTREGADOR, MediaType.APPLICATION_JSON));

        Optional<DadosEntregadorIdentidade> dados = client.buscarEntregador(ID);

        assertThat(dados).hasValueSatisfying(d -> {
            assertThat(d.id()).isEqualTo(ID);
            assertThat(d.nome()).isEqualTo("Nome do entregador");
            assertThat(d.telefone()).isEqualTo("87999990000");
            assertThat(d.veiculo()).isEqualTo("moto");
            assertThat(d.placa()).isEqualTo("ABC1D23");
            assertThat(d.criadoEmUtc()).isEqualTo(Instant.parse("2026-12-05T12:00:00Z"));
        });
        servidor.verify();
    }

    @Test
    void reaproveitaOTokenEnquantoValido() {
        esperaToken("tok-1", 600);
        servidor.expect(twice(), requestTo(ENTREGADOR_URL))
            .andExpect(header("Authorization", "Bearer tok-1"))
            .andRespond(withSuccess(CORPO_ENTREGADOR, MediaType.APPLICATION_JSON));

        client.buscarEntregador(ID);
        client.buscarEntregador(ID);

        servidor.verify();
    }

    @Test
    void pedeNovoTokenQuandoEstaPertoDeExpirar() {
        // expira em 10 s, menos que a margem de 30 s: já é considerado vencido na próxima chamada
        esperaToken("tok-1", 10);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andExpect(header("Authorization", "Bearer tok-1"))
            .andRespond(withSuccess(CORPO_ENTREGADOR, MediaType.APPLICATION_JSON));
        esperaToken("tok-2", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andExpect(header("Authorization", "Bearer tok-2"))
            .andRespond(withSuccess(CORPO_ENTREGADOR, MediaType.APPLICATION_JSON));

        client.buscarEntregador(ID);
        client.buscarEntregador(ID);

        servidor.verify();
    }

    @Test
    void entregadorInexistenteNaIdentidadeDevolveVazio() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                .body("{\"erro\":true,\"mensagem\":\"Entregador não encontrado\"}"));

        assertThat(client.buscarEntregador(ID)).isEmpty();
        servidor.verify();
    }

    @Test
    void tokenRecusadoPeloPerfisERenovadoUmaVez() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andExpect(header("Authorization", "Bearer tok-1"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        esperaToken("tok-2", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andExpect(header("Authorization", "Bearer tok-2"))
            .andRespond(withSuccess(CORPO_ENTREGADOR, MediaType.APPLICATION_JSON));

        assertThat(client.buscarEntregador(ID)).isPresent();
        servidor.verify();
    }

    @Test
    void tokenRecusadoDuasVezesVira503() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        esperaToken("tok-2", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.buscarEntregador(ID))
            .isInstanceOf(ServicoIndisponivelException.class)
            .hasMessageContaining("Perfis");
        servidor.verify();
    }

    @Test
    void escopoInsuficienteOuErroDoPerfisVira503() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.buscarEntregador(ID)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void perfisForaDoArVira503() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.buscarEntregador(ID)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void perfisSemRespostaVira503() {
        esperaToken("tok-1", 600);
        servidor.expect(once(), requestTo(ENTREGADOR_URL))
            .andRespond(withException(new IOException("Read timed out")));

        assertThatThrownBy(() -> client.buscarEntregador(ID))
            .isInstanceOf(ServicoIndisponivelException.class)
            .hasRootCauseInstanceOf(IOException.class);
    }

    @Test
    void credencialRecusadaPeloAuthVira503() {
        servidor.expect(once(), requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.buscarEntregador(ID)).isInstanceOf(ServicoIndisponivelException.class);
        servidor.verify();
    }

    @Test
    void authSemRespostaVira503() {
        servidor.expect(once(), requestTo(TOKEN_URL)).andRespond(withException(new IOException("connect timed out")));

        assertThatThrownBy(() -> client.buscarEntregador(ID)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void authSemAccessTokenVira503() {
        servidor.expect(once(), requestTo(TOKEN_URL))
            .andRespond(withSuccess("{\"token_type\": \"Bearer\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.buscarEntregador(ID)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void semSegredoAIntegracaoFicaDesligadaENaoChamaNada() {
        PerfisClient desligado = novoCliente("  ");

        assertThat(desligado.habilitado()).isFalse();
        assertThat(desligado.buscarEntregador(ID)).isEmpty();
        servidor.verify();
    }

    @Test
    void construtorDeProducaoUsaAsUrlsConfiguradas() {
        PerfisClient producao = new PerfisClient(AUTH, PERFIS, "logistica_frota", null, PERFIS,
            "entregadores:ler_integracao", java.time.Duration.ofSeconds(1), java.time.Duration.ofSeconds(1));

        assertThat(producao.habilitado()).isFalse();
    }
}
