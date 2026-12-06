package br.com.delivery.tracking.seguranca;
import br.com.delivery.tracking.exception.AcessoNegadoException;
import br.com.delivery.tracking.exception.NaoAutenticadoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Antes de cada rota de /api/v1/entregas: le o token, valida no RBAC e confere a role.
 *  - POST .../localizacoes                  -> ENTREGADOR
 *  - GET  .../localizacao e .../rastreamento -> CLIENTE, LOJA, ADMIN
 */
@Component
public class AutenticacaoInterceptor implements HandlerInterceptor {
    public static final String ATRIBUTO_USUARIO = "usuarioAutenticado";

    private static final Logger log = LoggerFactory.getLogger(AutenticacaoInterceptor.class);
    private static final Set<String> SO_ENTREGADOR = Set.of("ENTREGADOR");
    private static final Set<String> QUEM_ACOMPANHA = Set.of("CLIENTE", "LOJA", "ADMIN");

    private final RbacClient rbac;

    public AutenticacaoInterceptor(RbacClient rbac) {
        this.rbac = rbac;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Set<String> permitidas = rolesPermitidas(request.getMethod(), request.getRequestURI());
        if (permitidas == null) {
            return true; // rota sem regra (ex.: rota inexistente, que vira 404)
        }

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)
            || authorization.substring(7).isBlank()) {
            throw new NaoAutenticadoException("Token ausente: envie o header Authorization: Bearer <token>");
        }

        UsuarioAutenticado usuario = rbac.validar(authorization);
        String role = usuario.role().toUpperCase(Locale.ROOT);
        if (!permitidas.contains(role)) {
            log.info("Acesso negado: role {} em {} {}", role, request.getMethod(), request.getRequestURI());
            throw new AcessoNegadoException("Perfil " + role + " nao tem acesso a esta rota");
        }

        request.setAttribute(ATRIBUTO_USUARIO, usuario);
        return true;
    }

    static Set<String> rolesPermitidas(String metodo, String uri) {
        if ("POST".equals(metodo) && uri.endsWith("/localizacoes")) {
            return SO_ENTREGADOR;
        }
        if ("GET".equals(metodo) && (uri.endsWith("/localizacao") || uri.endsWith("/rastreamento"))) {
            return QUEM_ACOMPANHA;
        }
        return null;
    }
}
