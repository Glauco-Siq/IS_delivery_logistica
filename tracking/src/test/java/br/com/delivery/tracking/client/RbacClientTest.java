package br.com.delivery.tracking.seguranca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.delivery.tracking.exception.AcessoNegadoException;
import br.com.delivery.tracking.exception.IdentidadeIndisponivelException;
import br.com.delivery.tracking.exception.NaoAutenticadoException;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RbacClientTest {

    private static final String URL = "http://rbac.teste/v1/tokens/validar";
    private static final String TOKEN = "Bearer abc";

    private MockRestServiceServer rbac;
    private RbacClient cliente;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        rbac = MockRestServiceServer.bindTo(builder).build();
        cliente = new RbacClient(builder, "http://rbac.teste");
    }

    private void rbacResponde(String json) {
        rbac.expect(requestTo(URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, TOKEN))
            .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    void tokenAtivoDevolveUsuario() {
        rbacResponde("""
            {"ativo": true, "conta_id": "conta-1", "role": "ENTREGADOR",
             "jti": "j-1", "permissoes": ["localizacao:enviar"]}
            """);

        UsuarioAutenticado usuario = cliente.validar(TOKEN);

        assertEquals("conta-1", usuario.contaId());
        assertEquals("ENTREGADOR", usuario.role());
        assertEquals(List.of("localizacao:enviar"), usuario.permissoes());
        rbac.verify();
    }

    @Test
    void semPermissoesViraListaVazia() {
        rbacResponde("""
            {"ativo": true, "conta_id": "conta-1", "role": "CLIENTE"}
            """);

        assertTrue(cliente.validar(TOKEN).permissoes().isEmpty());
    }

    @Test
    void tokenInativoDa401() {
        rbacResponde("""
            {"ativo": false, "conta_id": "conta-1", "role": "CLIENTE"}
            """);

        assertThrows(NaoAutenticadoException.class, () -> cliente.validar(TOKEN));
    }

    @Test
    void rbacRecusaComTokenInvalidoDa401() {
        rbac.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(NaoAutenticadoException.class, () -> cliente.validar(TOKEN));
    }

    @Test
    void rbacNegaDa403() {
        rbac.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThrows(AcessoNegadoException.class, () -> cliente.validar(TOKEN));
    }

    @Test
    void rbacComErroInternoDa503() {
        rbac.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThrows(IdentidadeIndisponivelException.class, () -> cliente.validar(TOKEN));
    }

    @Test
    void rbacSemRespostaDa503() {
        rbac.expect(requestTo(URL)).andRespond(withException(new IOException("timeout")));

        assertThrows(IdentidadeIndisponivelException.class, () -> cliente.validar(TOKEN));
    }
}
