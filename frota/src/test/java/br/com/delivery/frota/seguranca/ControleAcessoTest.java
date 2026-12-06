package br.com.delivery.frota.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.exceptions.AcessoNegadoException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ControleAcessoTest {

    private final ControleAcesso acesso = new ControleAcesso();
    private final UUID proprio = UUID.randomUUID();
    private final UUID outro = UUID.randomUUID();

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    private void logado(String role) {
        UsuarioAutenticado usuario = new UsuarioAutenticado(proprio, role, List.of());
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(usuario, null, List.of()));
    }

    @Test
    void semTokenNaoRestringe() {
        assertThatCode(() -> {
            acesso.exigirAdmin();
            acesso.exigirAdminOuProprioEntregador(outro);
            acesso.verificarAlteracaoDeStatus(outro, StatusEntregador.OCUPADO);
        }).doesNotThrowAnyException();
        assertThat(ControleAcesso.usuarioAtual()).isEmpty();
    }

    @Test
    void autenticacaoQueNaoVeioDoRbacEhIgnorada() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("x", null));

        assertThat(ControleAcesso.usuarioAtual()).isEmpty();
    }

    @Test
    void adminPodeTudo() {
        logado("ADMIN");

        assertThatCode(() -> {
            acesso.exigirAdmin();
            acesso.exigirAdminOuProprioEntregador(outro);
            acesso.verificarAlteracaoDeStatus(outro, StatusEntregador.OCUPADO);
        }).doesNotThrowAnyException();
    }

    @Test
    void entregadorSoAcessaOProprioCadastro() {
        logado("ENTREGADOR");

        assertThatCode(() -> acesso.exigirAdminOuProprioEntregador(proprio)).doesNotThrowAnyException();
        assertThatThrownBy(() -> acesso.exigirAdminOuProprioEntregador(outro))
            .isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(acesso::exigirAdmin)
            .isInstanceOf(AcessoNegadoException.class)
            .hasMessageContaining("ENTREGADOR");
    }

    @ParameterizedTest
    @EnumSource(value = StatusEntregador.class, names = {"DISPONIVEL", "INATIVO"})
    void entregadorPodeFicarDisponivelOuInativo(StatusEntregador status) {
        logado("ENTREGADOR");

        assertThatCode(() -> acesso.verificarAlteracaoDeStatus(proprio, status)).doesNotThrowAnyException();
    }

    @Test
    void entregadorNaoSeColocaComoOcupado() {
        logado("ENTREGADOR");

        assertThatThrownBy(() -> acesso.verificarAlteracaoDeStatus(proprio, StatusEntregador.OCUPADO))
            .isInstanceOf(AcessoNegadoException.class)
            .hasMessageContaining("Despacho");
    }

    @Test
    void entregadorNaoAlteraOStatusDeOutro() {
        logado("ENTREGADOR");

        assertThatThrownBy(() -> acesso.verificarAlteracaoDeStatus(outro, StatusEntregador.DISPONIVEL))
            .isInstanceOf(AcessoNegadoException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "LOJA"})
    void clienteELojaNaoUsamAFrota(String role) {
        logado(role);

        assertThatThrownBy(acesso::exigirAdmin).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> acesso.exigirAdminOuProprioEntregador(proprio))
            .isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> acesso.verificarAlteracaoDeStatus(proprio, StatusEntregador.DISPONIVEL))
            .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void escapaTextoParaJson() {
        assertThat(RespostaErroJson.escapar("a \"b\" \\ c\n\r\t\u0001")).isEqualTo("a \\\"b\\\" \\\\ c\\n\\r\\t\\u0001");
        assertThat(RespostaErroJson.escapar(null)).isEmpty();
    }
}
