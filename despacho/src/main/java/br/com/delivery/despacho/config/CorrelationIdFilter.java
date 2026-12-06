package br.com.delivery.despacho.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propaga o header {@code X-Correlation-Id} e registra no console cada chamada recebida nas
 * rotas {@code /api/} (RNF-06: por exemplo, Pedidos acionando o Despacho aparece aqui com o mesmo
 * correlationId que o Despacho repassa à Frota e ao Tracking).
 */
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    private static final String HEADER = "X-Correlation-Id";

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        MDC.put("correlationId", correlationId);
        response.setHeader(HEADER, correlationId);

        boolean registrar = request.getRequestURI() != null && request.getRequestURI().startsWith("/api/");
        String rota = request.getQueryString() == null
            ? request.getRequestURI()
            : request.getRequestURI() + "?" + request.getQueryString();
        long inicio = System.currentTimeMillis();
        if (registrar) {
            log.info("Despacho recebeu {} {} [correlationId={}]", request.getMethod(), rota, correlationId);
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (registrar) {
                log.info("Despacho respondeu {} {} -> {} ({} ms) [correlationId={}]", request.getMethod(), rota,
                    response.getStatus(), System.currentTimeMillis() - inicio, correlationId);
            }
            MDC.remove("correlationId");
        }
    }
}
