package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Size;

/**
 * Cálculo de frete no checkout (chamado por Pedidos, Eq. 3).
 *
 * <p>Cada ponto pode vir por coordenadas ou por endereço em texto (rua, número, bairro, cidade e UF,
 * sem complemento). Se vierem os dois, valem as coordenadas.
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
    /** Só por coordenadas (formato usado antes dos endereços). */
    public FreteRequestDTO(Double latitudeOrigem, Double longitudeOrigem,
                           Double latitudeDestino, Double longitudeDestino) {
        this(latitudeOrigem, longitudeOrigem, null, latitudeDestino, longitudeDestino, null);
    }
}
