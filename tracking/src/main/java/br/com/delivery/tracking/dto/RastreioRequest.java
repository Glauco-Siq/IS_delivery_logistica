package br.com.delivery.tracking.dto;

import jakarta.validation.constraints.NotBlank;

public record RastreioRequest (
    @NotBlank(message = "despachoId é obrigatório")
    String despachoId,

    @NotBlank(message = "pedidoId é obrigatório")
    String pedidoId,

    @NotBlank(message = "entregadorId é obrigatório")
    String entregadorId
){
}
