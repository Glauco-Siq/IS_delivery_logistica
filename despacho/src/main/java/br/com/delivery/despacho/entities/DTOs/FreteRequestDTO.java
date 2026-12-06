package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Size;

/**
 * Cálculo de frete antes do pedido. Origem (loja) e destino (cliente) vêm por coordenadas ou
 * pelo endereço em texto; se vierem os dois, valem as coordenadas.
 */
public record FreteRequestDTO(
    Double latitudeOrigem,
    Double longitudeOrigem,
    @JsonAlias("endereco_origem")
    @Size(max = 300) String enderecoOrigem,
    Double latitudeDestino,
    Double longitudeDestino,
    @JsonAlias("endereco_destino")
    @Size(max = 300) String enderecoDestino
) {
    /** Origem e destino só por coordenadas. */
    public FreteRequestDTO(Double latitudeOrigem, Double longitudeOrigem,
                           Double latitudeDestino, Double longitudeDestino) {
        this(latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, null);
    }
}
