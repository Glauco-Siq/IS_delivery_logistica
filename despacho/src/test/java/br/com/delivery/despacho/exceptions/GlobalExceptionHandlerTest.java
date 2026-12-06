package br.com.delivery.despacho.exceptions;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void erroDeNegocioUsaOStatusEAMensagemDaExcecao() {
        ResponseEntity<ErrorResponseDTO> resposta = handler.handleBusinessException(
            new BusinessException("Despacho não encontrado", HttpStatus.NOT_FOUND)
        );

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().erro());
        assertEquals("Despacho não encontrado", resposta.getBody().mensagem());
    }

    @Test
    void erroInesperadoRetorna500SemExporDetalhesInternos() {
        ResponseEntity<ErrorResponseDTO> resposta = handler.handleGeneric(
            new IllegalStateException("senha do banco: 1234")
        );

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().erro());
        assertEquals("Erro interno no serviço de despacho", resposta.getBody().mensagem());
    }

    @Test
    void servicoDependenteForaDoArRetorna503() {
        ResponseEntity<ErrorResponseDTO> resposta = handler.handleDependenciaIndisponivel(
            new ResourceAccessException("Connection refused")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().erro());
    }
}
