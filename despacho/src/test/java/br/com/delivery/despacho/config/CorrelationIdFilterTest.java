package br.com.delivery.despacho.config;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private static final String HEADER = "X-Correlation-Id";

    private final CorrelationIdFilter filtro = new CorrelationIdFilter();

    @AfterEach
    void limparMdc() {
        MDC.clear();
    }

    @Test
    void deveReaproveitarOCorrelationIdRecebido() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER, "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuranteARequisicao = new AtomicReference<>();

        filtro.doFilter(request, response, (req, res) -> mdcDuranteARequisicao.set(MDC.get("correlationId")));

        assertEquals("abc-123", response.getHeader(HEADER));
        assertEquals("abc-123", mdcDuranteARequisicao.get());
    }

    @Test
    void deveGerarUmUuidQuandoOHeaderNaoVier() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filtro.doFilter(new MockHttpServletRequest(), response, (req, res) -> { });

        String gerado = response.getHeader(HEADER);
        assertNotNull(gerado);
        assertDoesNotThrow(() -> UUID.fromString(gerado));
    }

    @Test
    void deveGerarUmUuidQuandoOHeaderVierEmBranco() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER, "   ");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filtro.doFilter(request, response, (req, res) -> { });

        String gerado = response.getHeader(HEADER);
        assertNotNull(gerado);
        assertDoesNotThrow(() -> UUID.fromString(gerado));
    }

    @Test
    void deveLimparOMdcAoFinalDaRequisicao() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER, "abc-123");

        filtro.doFilter(request, new MockHttpServletResponse(), (req, res) -> { });

        assertNull(MDC.get("correlationId"));
    }

    @Test
    void deveLimparOMdcMesmoQuandoARequisicaoFalha() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER, "abc-123");

        assertThrows(ServletException.class, () ->
            filtro.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
                throw new ServletException("falha no controller");
            })
        );

        assertNull(MDC.get("correlationId"));
    }
}
