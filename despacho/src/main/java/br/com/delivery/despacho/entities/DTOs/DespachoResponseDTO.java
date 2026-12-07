package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record DespachoResponseDTO(
    @Schema(description = "id do despacho: use para consultar ou cancelar")
    UUID id,
    @Schema(example = "PED-123")
    String pedidoId,
    @Schema(description = "Entregador alocado (id na Frota, o mesmo da Identidade)")
    UUID entregadorId,
    @Schema(example = "-8.8828")
    Double latitudeOrigem,
    @Schema(example = "-36.4969")
    Double longitudeOrigem,
    @Schema(example = "-8.895")
    Double latitudeDestino,
    @Schema(example = "-36.488")
    Double longitudeDestino,
    @Schema(description = "Distância em linha reta, em metros", example = "1672")
    Integer distanciaMetros,
    @Schema(description = "Frete em centavos", example = "751")
    Integer freteCentavos,
    @Schema(description = "alocado, coletado, em_rota, entregue ou cancelado", example = "alocado")
    StatusDespacho status,
    Instant criadoEm,
    Instant atualizadoEm,
    @Schema(example = "<sub do token do cliente>")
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
