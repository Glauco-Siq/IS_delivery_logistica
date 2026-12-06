package br.com.delivery.tracking.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Casos do GlobalExceptionHandler que não dá para provocar facilmente pela API,
 * como um erro inesperado (500).
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void erroInesperadoRetorna500SemExporDetalhesInternos() {
        ResponseEntity<ErroResponse> resposta =
                handler.erroInesperado(new IllegalStateException("conexão com o banco caiu"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().erro());
        assertEquals("Ocorreu um erro inesperado", resposta.getBody().mensagem());
    }

    @Test
    void recursoNaoEncontradoRetorna404ComAMensagemDaExcecao() {
        ResponseEntity<ErroResponse> resposta =
                handler.naoEncontrado(new RecursoNaoEncontradoException("Despacho não encontrado"));

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().erro());
        assertEquals("Despacho não encontrado", resposta.getBody().mensagem());
    }
}
