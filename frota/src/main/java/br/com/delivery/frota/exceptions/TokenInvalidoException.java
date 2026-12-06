package br.com.delivery.frota.exceptions;

/** Token ausente, inválido, expirado ou revogado (401). */
public class TokenInvalidoException extends RuntimeException {
    public TokenInvalidoException(String message) {
        super(message);
    }
}
