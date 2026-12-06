package br.com.delivery.frota.seguranca;

import java.util.List;
import java.util.UUID;

/**
 * Usuário do token validado pelo RBAC. {@code contaId} é o mesmo UUID do perfil
 * na Identidade e, para entregadores, o mesmo id do entregador na Frota.
 */
public record UsuarioAutenticado(UUID contaId, String role, List<String> permissoes) {

    public static final String ADMIN = "ADMIN";
    public static final String ENTREGADOR = "ENTREGADOR";

    public boolean admin() {
        return ADMIN.equalsIgnoreCase(role);
    }

    public boolean entregador() {
        return ENTREGADOR.equalsIgnoreCase(role);
    }
}
