package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pedido de alocação de entregador.
 *
 * <p>pedidoId e clienteId são texto (1 a 128 caracteres): o formato dos ids ainda não foi
 * fechado com Pedidos (Eq. 3), então aceitamos tanto UUID quanto ids como "ped-123".
 * Os nomes em snake_case (pedido_id, cliente_id, endereco_origem, endereco_destino) também são
 * aceitos, como as outras equipes usam. clienteId é opcional, mas sem ele o aviso de entrega
 * concluída para Notificações (Eq. 5) não é enviado.
 *
 * <p>Origem (loja) e destino (cliente) vêm por coordenadas ou, se elas faltarem, pelo endereço
 * em texto, que o Despacho converte em coordenadas (geocoding). Se vierem os dois, valem as
 * coordenadas.
 */
public record DespachoRequestDTO(
    @JsonAlias("pedido_id")
    @NotBlank @Size(max = 128) String pedidoId,
    Double latitudeOrigem,
    Double longitudeOrigem,
    @JsonAlias("endereco_origem")
    @Size(max = 300) String enderecoOrigem,
    Double latitudeDestino,
    Double longitudeDestino,
    @JsonAlias("endereco_destino")
    @Size(max = 300) String enderecoDestino,
    @JsonAlias("cliente_id")
    @Size(max = 128) String clienteId
) {
    /** Origem e destino só por coordenadas. */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem,
                              Double latitudeDestino, Double longitudeDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, null, clienteId);
    }

    /** Destino por coordenadas; origem por coordenadas ou endereço. */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem, String enderecoOrigem,
                              Double latitudeDestino, Double longitudeDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, enderecoOrigem, latitudeDestino, longitudeDestino, null, clienteId);
    }
}
