package br.com.delivery.despacho.entities.DTOs;

import br.com.delivery.despacho.entities.StatusDespacho;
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
    String pedidoId,
    StatusDespacho status,
    String statusPedido,
    UUID entregadorId,
    String entregadorNome,
    Double latitudeAtual,
    Double longitudeAtual,
    Instant posicaoRegistradaEm,
    Integer distanciaTotalMetros,
    Integer distanciaRestanteMetros,
    double progresso,
    int etaMin
) {}
