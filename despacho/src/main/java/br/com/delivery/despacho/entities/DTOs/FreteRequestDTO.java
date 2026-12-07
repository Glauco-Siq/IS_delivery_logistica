package br.com.delivery.despacho.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Cálculo de frete no checkout (chamado por Pedidos, Eq. 3).
 *
 * <p>Cada ponto pode vir por coordenadas ou por endereço em texto (rua, número, bairro, cidade e UF,
 * sem complemento). Se vierem os dois, valem as coordenadas. A origem também pode vir só pelo
 * restauranteId: aí o Despacho busca onde fica a loja no Catálogo (Eq. 2).
 */
@Schema(description = "Loja (origem) e cliente (destino). Loja: restauranteId, endereço ou coordenadas. Cliente: endereço ou coordenadas.")
public record FreteRequestDTO(
    @Schema(description = "Latitude da loja (opcional)", example = "-8.8828")
    Double latitudeOrigem,
    @Schema(description = "Longitude da loja (opcional)", example = "-36.4969")
    Double longitudeOrigem,
    @Schema(description = "Endereço da loja, se não vier restauranteId nem coordenadas", example = "Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE", maxLength = 300)
    @JsonAlias("endereco_origem")
    @Size(max = 300) String enderecoOrigem,
    @Schema(description = "Latitude do cliente (opcional; se vier, vale mais que o endereço)", example = "-8.8950")
    Double latitudeDestino,
    @Schema(description = "Longitude do cliente (opcional)", example = "-36.4880")
    Double longitudeDestino,
    @Schema(description = "Endereço do cliente: rua, número, bairro, cidade e UF, sem complemento", example = "Rua Dom José, 100, Centro, Garanhuns, PE", maxLength = 300)
    @JsonAlias("endereco_destino")
    @Size(max = 300) String enderecoDestino,
    @Schema(description = "id do restaurante no Catálogo (Equipe 2): o Despacho busca lá o endereço da loja", example = "7", maxLength = 64)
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
