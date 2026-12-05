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
) {
    // Formato antigo (só coordenadas), mantido para compatibilidade
    public DespachoRequestDTO(UUID pedidoId, Double latitudeOrigem, Double longitudeOrigem,
                              Double latitudeDestino, Double longitudeDestino) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino);
    }
}
