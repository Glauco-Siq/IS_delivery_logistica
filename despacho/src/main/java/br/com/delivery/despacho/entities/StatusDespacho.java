package br.com.delivery.despacho.entities;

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
}
