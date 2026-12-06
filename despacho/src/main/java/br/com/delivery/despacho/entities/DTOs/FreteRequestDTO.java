package br.com.delivery.despacho.entities.DTOs;

import jakarta.validation.constraints.NotNull;

public record FreteRequestDTO(
    @NotNull Double latitudeOrigem,
    @NotNull Double longitudeOrigem,
    @NotNull Double latitudeDestino,
    @NotNull Double longitudeDestino
) {}
