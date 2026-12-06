package br.com.delivery.frota.entities.DTOs;

import br.com.delivery.frota.StatusEntregador;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Entregador como a API devolve (seção 6 do documento de requisitos). */
@Schema(name = "Entregador")
public record EntregadorResponse(
    UUID id,
    @Schema(example = "Carlos Silva") String nome,
    @Schema(example = "81999990000") String telefone,
    @Schema(example = "moto") String veiculo,
    @Schema(example = "ABC1D23", nullable = true) String placa,
    @Schema(example = "disponivel", allowableValues = {"disponivel", "ocupado", "inativo"}) StatusEntregador status,
    @Schema(example = "2026-11-24T14:30:00Z") Instant criadoEm
) {
}
