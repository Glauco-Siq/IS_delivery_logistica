package br.com.delivery.frota.exceptions;

/** Valor de status recebido que não existe em {@code StatusEntregador} (vira 400). */
public class StatusInvalidoException extends IllegalArgumentException {
    public StatusInvalidoException(String message) {
        super(message);
    }
}
