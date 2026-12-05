package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Pedido de alocação de entregador.
 *
 * <p>pedidoId e clienteId são texto (1 a 128 caracteres): o formato dos ids ainda não foi
 * fechado com Pedidos (Eq. 3), então aceitamos tanto UUID quanto ids como "ped-123".
 * Os nomes em snake_case (pedido_id, cliente_id) também são aceitos, como as outras equipes usam.
 * clienteId é opcional, mas sem ele o aviso de entrega concluída para Notificações (Eq. 5) não é enviado.
 */
public record DespachoRequestDTO(
    @JsonAlias("pedido_id")
    @NotBlank @Size(max = 128) String pedidoId,
    @NotNull Double latitudeOrigem,
    @NotNull Double longitudeOrigem,
    @NotNull Double latitudeDestino,
    @NotNull Double longitudeDestino,
    @JsonAlias("cliente_id")
    @Size(max = 128) String clienteId
) {}
