package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.StatusDespacho;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Corpo do PATCH /despachos/{id}/status: {"status": "coletado" | "em_rota" | "entregue"}. */
public record AtualizacaoStatusDTO(
    @Schema(description = "coletado, em_rota ou entregue", example = "coletado")
    @NotNull StatusDespacho status
) {}
