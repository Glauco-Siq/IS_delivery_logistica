package br.com.delivery.despacho.entities.DTOs;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DespachoRequestDTO(
    @NotNull UUID pedidoId,
    Double latitudeOrigem,
    Double longitudeOrigem,
    String enderecoOrigem,
    @NotNull Double latitudeDestino,
    @NotNull Double longitudeDestino
) {}
