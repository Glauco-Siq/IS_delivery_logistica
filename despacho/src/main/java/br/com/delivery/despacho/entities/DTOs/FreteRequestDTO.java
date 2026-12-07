package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Size;

/**
 * Cálculo de frete no checkout (chamado por Pedidos, Eq. 3).
 *
 * <p>Cada ponto pode vir por coordenadas ou por endereço em texto (rua, número, bairro, cidade e UF,
 * sem complemento). Se vierem os dois, valem as coordenadas. A origem também pode vir só pelo
 * restauranteId: aí o Despacho busca onde fica a loja no Catálogo (Eq. 2).
 */
public record FreteRequestDTO(
    Double latitudeOrigem,
    Double longitudeOrigem,
    @JsonAlias("endereco_origem")
    @Size(max = 300) String enderecoOrigem,
    Double latitudeDestino,
    Double longitudeDestino,
    @JsonAlias("endereco_destino")
    @Size(max = 300) String enderecoDestino,
    @JsonAlias("restaurante_id")
    @Size(max = 64) String restauranteId
) {
    /** Só por coordenadas (formato usado antes dos endereços). */
    public FreteRequestDTO(Double latitudeOrigem, Double longitudeOrigem,
                           Double latitudeDestino, Double longitudeDestino) {
        this(latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, null, null);
    }

    /** Coordenadas ou endereços, sem restauranteId. */
    public FreteRequestDTO(Double latitudeOrigem, Double longitudeOrigem, String enderecoOrigem,
                           Double latitudeDestino, Double longitudeDestino, String enderecoDestino) {
        this(latitudeOrigem, longitudeOrigem, enderecoOrigem, latitudeDestino, longitudeDestino, enderecoDestino, null);
    }
}
