package br.com.delivery.despacho.entities;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DespachoTest {

    @Test
    void aoCriarPreencheCriadoEmEAtualizadoEmComOMesmoHorario() {
        Despacho despacho = new Despacho();

        despacho.aoCriar();

        assertNotNull(despacho.getCriadoEm());
        assertEquals(despacho.getCriadoEm(), despacho.getAtualizadoEm());
    }

    @Test
    void aoAtualizarMudaSoOAtualizadoEm() {
        Instant criadoEm = Instant.parse("2026-01-01T10:00:00Z");
        Despacho despacho = new Despacho();
        despacho.setCriadoEm(criadoEm);
        despacho.setAtualizadoEm(criadoEm);

        despacho.aoAtualizar();

        assertEquals(criadoEm, despacho.getCriadoEm());
        assertTrue(despacho.getAtualizadoEm().isAfter(criadoEm));
    }

    @Test
    void statusUsaOValorEmMinusculoDoContrato() {
        assertEquals("pendente", StatusDespacho.PENDENTE.getValor());
        assertEquals("alocado", StatusDespacho.ALOCADO.getValor());
        assertEquals("coletado", StatusDespacho.COLETADO.getValor());
        assertEquals("em_rota", StatusDespacho.EM_ROTA.getValor());
        assertEquals("entregue", StatusDespacho.ENTREGUE.getValor());
        assertEquals("cancelado", StatusDespacho.CANCELADO.getValor());
    }

    @Test
    void statusAceitaValorDoContratoOuNomeDoEnum() {
        assertEquals(StatusDespacho.EM_ROTA, StatusDespacho.deValor("em_rota"));
        assertEquals(StatusDespacho.EM_ROTA, StatusDespacho.deValor(" EM_ROTA "));
        assertEquals(StatusDespacho.ENTREGUE, StatusDespacho.deValor("Entregue"));
        assertNull(StatusDespacho.deValor(null));
    }

    @Test
    void statusDesconhecidoLancaErro() {
        assertThrows(IllegalArgumentException.class, () -> StatusDespacho.deValor("voando"));
    }
}
