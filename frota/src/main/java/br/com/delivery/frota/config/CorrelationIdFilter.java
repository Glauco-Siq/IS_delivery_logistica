package br.com.delivery.frota.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propaga o header {@code X-Correlation-Id} (padrão da equipe) e registra no console
 * cada chamada recebida: é a evidência de integração pedida no RNF-06
 * (ex.: o Despacho consultando a Frota aparece aqui com o mesmo correlationId).
 *
 * <p>Roda antes do Spring Security, para a validação do token no RBAC e as respostas
 * 401/403/503 também saírem nos logs com o correlationId.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);

        long inicio = System.currentTimeMillis();
        String rota = request.getQueryString() == null
            ? request.getRequestURI()
            : request.getRequestURI() + "?" + request.getQueryString();
        log.info("Frota recebeu {} {}", request.getMethod(), rota);
        try {
            filterChain.doFilter(request, response);
        } finally {
            log.info("Frota respondeu {} {} -> {} ({} ms)", request.getMethod(), rota,
                response.getStatus(), System.currentTimeMillis() - inicio);
            MDC.remove(MDC_KEY);
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/swagger-ui") || uri.startsWith("/v3/api-docs") || uri.startsWith("/actuator");
    }
}
