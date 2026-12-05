package br.com.delivery.despacho.services.utils;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HaversineTest {

    @Test
    void deveRetornarZeroParaMesmaCoordenada() {
        int distancia = Haversine.calcularDistanciaMetros(-8.8829, -36.4966, -8.8829, -36.4966);
        assertEquals(0, distancia);
    }

    @Test
    void deveCalcularDistanciaPositivaEntreDoisPontos() {
        int distancia = Haversine.calcularDistanciaMetros(-8.8829, -36.4966, -8.8910, -36.4820);
        assertTrue(distancia > 1800 && distancia < 1900);
    }
}
