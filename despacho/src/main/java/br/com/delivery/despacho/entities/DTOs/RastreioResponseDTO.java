package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.StatusDespacho;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * Resumo da entrega para a tela de acompanhamento do front (GET /despachos/rastreio).
 *
 * <p>Junta o despacho, o nome do entregador (Frota) e a última posição (Tracking), e já entrega
 * calculados o progresso do trajeto (0 a 1) e o tempo estimado de chegada.
 * {@code statusPedido} traduz o status da entrega para os status que o front usa
 * (em_preparo, saiu_para_entrega, entregue, cancelado).
 */
public record RastreioResponseDTO(
    UUID despachoId,
    @Schema(example = "PED-123")
    String pedidoId,
    @Schema(description = "Status da entrega: alocado, coletado, em_rota, entregue ou cancelado", example = "em_rota")
    StatusDespacho status,
    @Schema(description = "Status para a tela: em_preparo, saiu_para_entrega, entregue ou cancelado", example = "saiu_para_entrega")
    String statusPedido,
    UUID entregadorId,
    @Schema(description = "Nome do entregador (nulo se a Frota não responder)", example = "Carlos")
    String entregadorNome,
    @Schema(description = "Última posição do entregador. Nula sem token do cliente ou antes da primeira posição", example = "-8.8901")
    Double latitudeAtual,
    @Schema(example = "-36.4915")
    Double longitudeAtual,
    @Schema(description = "Quando a última posição foi registrada")
    Instant posicaoRegistradaEm,
    @Schema(description = "Distância total da entrega, em metros", example = "1672")
    Integer distanciaTotalMetros,
    @Schema(description = "Quanto falta, em metros", example = "627")
    Integer distanciaRestanteMetros,
    @Schema(description = "Progresso do trajeto, de 0 a 1", example = "0.63")
    double progresso,
    @Schema(description = "Previsão de chegada, em minutos", example = "2")
    int etaMin
) {}
