package br.com.delivery.despacho.entities.DTOs;

import io.swagger.v3.oas.annotations.media.Schema;

public record FreteResponseDTO(
    @Schema(description = "Distância em linha reta entre a loja e o cliente, em metros", example = "1672")
    Integer distanciaMetros,
    @Schema(description = "Frete em centavos: 500 + 150 por km", example = "751")
    Integer freteCentavos
) {}
