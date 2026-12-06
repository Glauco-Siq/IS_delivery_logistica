package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.StatusDespacho;
import jakarta.validation.constraints.NotNull;

/** Corpo do PATCH /despachos/{id}/status: {"status": "coletado" | "em_rota" | "entregue"}. */
public record AtualizacaoStatusDTO(
    @NotNull StatusDespacho status
) {}
