package br.com.delivery.despacho.entities.DTOs;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DespachoRequestDTO(
    @NotNull UUID pedidoId,
    @NotNull Double latitudeOrigem,
    @NotNull Double longitudeOrigem,
    @NotNull Double latitudeDestino,
    @NotNull Double longitudeDestino
) {}
