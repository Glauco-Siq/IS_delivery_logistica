package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import java.time.Instant;
import java.util.UUID;

public record DespachoResponseDTO(
    UUID id,
    String pedidoId,
    UUID entregadorId,
    Double latitudeOrigem,
    Double longitudeOrigem,
    Double latitudeDestino,
    Double longitudeDestino,
    Integer distanciaMetros,
    Integer freteCentavos,
    StatusDespacho status,
    Instant criadoEm,
    Instant atualizadoEm,
    String clienteId
) {
    public static DespachoResponseDTO fromEntity(Despacho d) {
        return new DespachoResponseDTO(
            d.getId(),
            d.getPedidoId(),
            d.getEntregadorId(),
            d.getLatitudeOrigem(),
            d.getLongitudeOrigem(),
            d.getLatitudeDestino(),
            d.getLongitudeDestino(),
            d.getDistanciaMetros(),
            d.getFreteCentavos(),
            d.getStatus(),
            d.getCriadoEm(),
            d.getAtualizadoEm(),
            d.getClienteId()
        );
    }
}
