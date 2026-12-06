package br.com.delivery.despacho.entities;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum StatusDespacho {
    PENDENTE("pendente"),
    ALOCADO("alocado"),
    COLETADO("coletado"),
    EM_ROTA("em_rota"),
    ENTREGUE("entregue"),
    CANCELADO("cancelado");

    private final String valor;

    StatusDespacho(String valor) {
        this.valor = valor;
    }

    @JsonValue
    public String getValor() {
        return valor;
    }

    /** Aceita o valor do contrato ("em_rota") ou o nome do enum ("EM_ROTA"), sem diferenciar maiúsculas. */
    @JsonCreator
    public static StatusDespacho deValor(String texto) {
        if (texto == null) {
            return null;
        }
        String normalizado = texto.trim();
        for (StatusDespacho status : values()) {
            if (status.valor.equalsIgnoreCase(normalizado) || status.name().equalsIgnoreCase(normalizado)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Status de despacho invalido: " + texto);
    }
}
