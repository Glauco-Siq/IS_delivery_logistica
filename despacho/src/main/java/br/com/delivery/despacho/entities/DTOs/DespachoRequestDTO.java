package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pedido de alocação de entregador (chamado por Pedidos, Eq. 3, quando o pedido é aprovado).
 *
 * <p>pedidoId e clienteId são texto (1 a 128 caracteres): o formato dos ids ainda não foi
 * fechado com Pedidos, então aceitamos tanto UUID quanto ids como "ped-123".
 * clienteId é o sub do token do cliente; sem ele o aviso de entrega concluída para
 * Notificações (Eq. 5) não é enviado.
 *
 * <p>Origem (loja) e destino (cliente) podem vir por coordenadas ou por endereço em texto
 * (rua, número, bairro, cidade e UF, sem complemento). Se vierem os dois, valem as coordenadas.
 * A origem também pode vir só pelo restauranteId: aí o Despacho busca onde fica a loja no Catálogo (Eq. 2),
 * como combinado com Pedidos.
 * Os nomes em snake_case (pedido_id, cliente_id, endereco_origem, endereco_destino, restaurante_id)
 * também são aceitos.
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
    @Size(max = 128) String clienteId,
    @JsonAlias("restaurante_id")
    @Size(max = 64) String restauranteId
) {
    /** Sem restauranteId (formato usado antes da busca da loja no Catálogo). */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem, String enderecoOrigem,
                              Double latitudeDestino, Double longitudeDestino, String enderecoDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, enderecoOrigem, latitudeDestino, longitudeDestino,
            enderecoDestino, clienteId, null);
    }

    /** Origem e destino só por coordenadas (formato usado antes do geocoding). */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem,
                              Double latitudeDestino, Double longitudeDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, null, clienteId, null);
    }

    /** Origem por endereço e destino por coordenadas (formato usado antes do endereço de destino). */
    public DespachoRequestDTO(String pedidoId, Double latitudeOrigem, Double longitudeOrigem, String enderecoOrigem,
                              Double latitudeDestino, Double longitudeDestino, String clienteId) {
        this(pedidoId, latitudeOrigem, longitudeOrigem, enderecoOrigem, latitudeDestino, longitudeDestino, null, clienteId, null);
    }
}
