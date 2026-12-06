package br.com.delivery.frota.seguranca;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.exceptions.AcessoNegadoException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Permissões por papel (RBAC da Identidade) nas rotas da Frota:
 * <ul>
 *   <li>ADMIN: tudo;</li>
 *   <li>ENTREGADOR: só o próprio cadastro (conta_id = id do entregador), e só pode se colocar
 *       como disponivel ou inativo — "ocupado" é definido pelo Despacho;</li>
 *   <li>CLIENTE e LOJA: nenhuma rota da Frota (403).</li>
 * </ul>
 * Requisição sem token (só aceita com FROTA_EXIGIR_TOKEN=false, ex.: o Despacho) não é
 * restringida aqui.
 */
@Component
public class ControleAcesso {

    public void exigirAdmin() {
        usuarioAtual().ifPresent(usuario -> {
            if (!usuario.admin()) {
                throw negado(usuario);
            }
        });
    }

    public void exigirAdminOuProprioEntregador(UUID idEntregador) {
        usuarioAtual().ifPresent(usuario -> {
            if (!usuario.admin() && !proprioEntregador(usuario, idEntregador)) {
                throw negado(usuario);
            }
        });
    }

    public void verificarAlteracaoDeStatus(UUID idEntregador, StatusEntregador novoStatus) {
        usuarioAtual().ifPresent(usuario -> {
            if (usuario.admin()) {
                return;
            }
            if (!proprioEntregador(usuario, idEntregador)) {
                throw negado(usuario);
            }
            if (novoStatus == StatusEntregador.OCUPADO) {
                throw new AcessoNegadoException(
                    "O entregador so pode se colocar como 'disponivel' ou 'inativo'; 'ocupado' e definido pelo Despacho.");
            }
        });
    }

    private static boolean proprioEntregador(UsuarioAutenticado usuario, UUID idEntregador) {
        return usuario.entregador() && usuario.contaId().equals(idEntregador);
    }

    private static AcessoNegadoException negado(UsuarioAutenticado usuario) {
        return new AcessoNegadoException("O papel " + usuario.role() + " nao tem permissao para esta operacao.");
    }

    static Optional<UsuarioAutenticado> usuarioAtual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return Optional.of(usuario);
        }
        return Optional.empty();
    }
}
