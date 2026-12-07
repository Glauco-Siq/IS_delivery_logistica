package br.com.delivery.tracking.seguranca;

import java.util.List;

public record UsuarioAutenticado(String contaId, String role, List<String> permissoes) {
}
