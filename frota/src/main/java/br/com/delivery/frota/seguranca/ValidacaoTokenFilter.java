package br.com.delivery.frota.seguranca;

import br.com.delivery.frota.exceptions.AcessoNegadoException;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import br.com.delivery.frota.exceptions.TokenInvalidoException;
import br.com.delivery.frota.integracoes.RbacClient;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * RNF-07: quando a requisição traz {@code Authorization: Bearer <token>}, valida o token
 * online no RBAC e coloca o usuário (conta_id + role) no contexto de segurança.
 * Token recusado → 401; RBAC indisponível → 503 (falha fechada).
 *
 * <p>Sem header a requisição segue anônima; se ela pode ou não continuar é decidido no
 * {@link br.com.delivery.frota.config.SecurityConfig} (FROTA_EXIGIR_TOKEN).
 *
 * <p>Não é um {@code @Component} de propósito: é criado no SecurityConfig para rodar
 * só dentro da cadeia do Spring Security (como bean, o Spring Boot o registraria duas vezes).
 */
@Slf4j
public class ValidacaoTokenFilter extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final RbacClient rbacClient;

    public ValidacaoTokenFilter(RbacClient rbacClient) {
        this.rbacClient = rbacClient;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || authorization.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorization.regionMatches(true, 0, PREFIXO, 0, PREFIXO.length())
            || authorization.substring(PREFIXO.length()).isBlank()) {
            RespostaErroJson.escrever(response, HttpServletResponse.SC_UNAUTHORIZED,
                "Header Authorization invalido. Use: Bearer <token>");
            return;
        }

        UsuarioAutenticado usuario;
        try {
            usuario = rbacClient.validar(authorization);
        } catch (TokenInvalidoException ex) {
            RespostaErroJson.escrever(response, HttpServletResponse.SC_UNAUTHORIZED, ex.getMessage());
            return;
        } catch (AcessoNegadoException ex) {
            RespostaErroJson.escrever(response, HttpServletResponse.SC_FORBIDDEN, ex.getMessage());
            return;
        } catch (ServicoIndisponivelException ex) {
            RespostaErroJson.escrever(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, ex.getMessage());
            return;
        }

        log.info("Frota: token valido para a conta {} (papel {})", usuario.contaId(), usuario.role());
        UsernamePasswordAuthenticationToken autenticacao = UsernamePasswordAuthenticationToken.authenticated(
            usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + usuario.role())));
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Só as rotas da API passam pelo RBAC; saúde e Swagger continuam públicos. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }
}
