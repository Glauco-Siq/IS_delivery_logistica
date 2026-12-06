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
 * Os nomes em snake_case (pedido_id, cliente_id, endereco_origem) também são aceitos, como as
 * outras equipes usam. clienteId é opcional, mas sem ele o aviso de entrega concluída para
 * Notificações (Eq. 5) não é enviado.
 *
 * <p>A origem vem por coordenadas ou, se elas faltarem, pelo endereço da loja (geocoding).
 */
public record DespachoRequestDTO(
    @JsonAlias("pedido_id")
    @NotBlank @Size(max = 128) String pedidoId,
    Double latitudeOrigem,
    Double longitudeOrigem,
    @JsonAlias("endereco_origem")
    String enderecoOrigem,
    @NotNull Double latitudeDestino,
    @NotNull Double longitudeDestino,
    @JsonAlias("cliente_id")
    @Size(max = 128) String clienteId
) {
    /** Origem só por coordenadas (formato usado antes do geocoding). */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem,
                              Double latitudeDestino, Double longitudeDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, clienteId);
    }
}
