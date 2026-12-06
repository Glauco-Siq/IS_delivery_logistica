package br.com.delivery.frota.exceptions;

/** Token válido, mas o papel do usuário não permite a operação (403). */
public class AcessoNegadoException extends RuntimeException {
    public AcessoNegadoException(String message) {
        super(message);
    }
}
