package br.com.delivery.frota.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Dados cadastrais que podem ser atualizados (RF-FRO-04).
 * A placa é opcional: bicicleta, por exemplo, não tem placa.
 */
@Schema(name = "EntregadorAtualizacao")
public record EntregadorAtualizacaoDto(
    @Schema(example = "Carlos Silva")
    @NotBlank(message = "O nome do entregador e obrigatorio")
    String nome,

    @Schema(example = "81999990000")
    @NotBlank(message = "O telefone do entregador e obrigatorio")
    String telefone,

    @Schema(example = "moto")
    @JsonAlias("tipoVeiculo")
    @NotBlank(message = "O veiculo do entregador e obrigatorio")
    String veiculo,

    @Schema(example = "ABC1D23", nullable = true)
    String placa
) {
}
