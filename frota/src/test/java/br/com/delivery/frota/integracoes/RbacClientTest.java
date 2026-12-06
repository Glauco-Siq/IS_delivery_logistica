package br.com.delivery.frota.integracoes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.delivery.frota.exceptions.AcessoNegadoException;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import br.com.delivery.frota.exceptions.TokenInvalidoException;
import br.com.delivery.frota.seguranca.UsuarioAutenticado;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RbacClientTest {

    private static final String URL = "http://rbac.teste/v1/tokens/validar";
    private static final UUID CONTA = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");

    private MockRestServiceServer servidor;
    private RbacClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        client = new RbacClient(builder, "http://rbac.teste");
    }

    @Test
    void repassaOTokenOriginalEDevolveContaEPapel() {
        servidor.expect(requestTo(URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer token-do-usuario"))
            .andRespond(withSuccess("""
                {"ativo": true, "conta_id": "%s", "role": "ENTREGADOR", "jti": "abc",
                 "permissoes": ["entregas:ler", "entregas:atualizar"]}
                """.formatted(CONTA), MediaType.APPLICATION_JSON));

        UsuarioAutenticado usuario = client.validar("Bearer token-do-usuario");

        assertThat(usuario.contaId()).isEqualTo(CONTA);
        assertThat(usuario.role()).isEqualTo("ENTREGADOR");
        assertThat(usuario.entregador()).isTrue();
        assertThat(usuario.admin()).isFalse();
        assertThat(usuario.permissoes()).containsExactly("entregas:ler", "entregas:atualizar");
        servidor.verify();
    }

    @Test
    void semPermissoesNaRespostaViraListaVazia() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess("""
            {"ativo": true, "conta_id": "%s", "role": "ADMIN", "jti": "abc"}
            """.formatted(CONTA), MediaType.APPLICATION_JSON));

        assertThat(client.validar("Bearer x").permissoes()).isEqualTo(List.of());
    }

    @Test
    void tokenRecusadoPeloRbacVira401() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"erro\":true,\"mensagem\":\"Token inválido, expirado ou revogado\"}"));

        assertThatThrownBy(() -> client.validar("Bearer vencido"))
            .isInstanceOf(TokenInvalidoException.class)
            .hasMessage("Token invalido, expirado ou revogado");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"ativo\": false, \"conta_id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\", \"role\": \"ADMIN\"}",
        "{\"ativo\": true, \"role\": \"ADMIN\"}",
        "{\"ativo\": true, \"conta_id\": \"3fa85f64-5717-4562-b3fc-2c963f66afa6\"}"
    })
    void respostaSemTokenAtivoOuIncompletaVira401(String corpo) {
        servidor.expect(requestTo(URL)).andRespond(withSuccess(corpo, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.validar("Bearer x")).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void acessoNegadoPeloRbacVira403() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.validar("Bearer x")).isInstanceOf(AcessoNegadoException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 502, 503, 422})
    void erroDoRbacVira503(int status) {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.valueOf(status)));

        assertThatThrownBy(() -> client.validar("Bearer x"))
            .isInstanceOf(ServicoIndisponivelException.class)
            .hasMessageContaining("RBAC");
    }

    @Test
    void rbacSemRespostaVira503() {
        servidor.expect(requestTo(URL)).andRespond(withException(new IOException("Read timed out")));

        assertThatThrownBy(() -> client.validar("Bearer x"))
            .isInstanceOf(ServicoIndisponivelException.class)
            .hasRootCauseInstanceOf(IOException.class);
    }

    @Test
    void construtorDeProducaoCriaOCliente() {
        assertThat(new RbacClient("http://rbac.teste", Duration.ofSeconds(1), Duration.ofSeconds(1))).isNotNull();
    }
}
