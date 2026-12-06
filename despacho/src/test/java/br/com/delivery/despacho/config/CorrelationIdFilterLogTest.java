package br.com.delivery.despacho.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** RNF-06: chamadas recebidas nas rotas /api/ aparecem no console com o correlationId. */
@ExtendWith(OutputCaptureExtension.class)
class CorrelationIdFilterLogTest {

    private final CorrelationIdFilter filtro = new CorrelationIdFilter();

    @Test
    void registraAChamadaRecebidaEAResposta(CapturedOutput saida) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/despachos");
        request.setQueryString("pedido_id=123");
        request.addHeader("X-Correlation-Id", "cid-pedidos");

        filtro.doFilter(request, new MockHttpServletResponse(),
            (req, res) -> ((HttpServletResponse) res).setStatus(404));

        assertThat(saida).contains(
            "Despacho recebeu GET /api/v1/despachos?pedido_id=123 [correlationId=cid-pedidos]",
            "Despacho respondeu GET /api/v1/despachos?pedido_id=123 -> 404");
    }

    @Test
    void naoRegistraRotasForaDaApi(CapturedOutput saida) throws Exception {
        filtro.doFilter(new MockHttpServletRequest("GET", "/saude"), new MockHttpServletResponse(), (req, res) -> { });

        assertThat(saida).doesNotContain("Despacho recebeu");
    }
}
