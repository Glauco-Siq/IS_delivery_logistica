package br.com.delivery.tracking.exception;

public class IdentidadeIndisponivelException extends RuntimeException {
    public IdentidadeIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
