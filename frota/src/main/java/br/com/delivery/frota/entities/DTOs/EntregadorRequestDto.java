package br.com.delivery.frota.entities.DTOs;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

/**
 * Registro operacional do entregador na Frota.
 *
 * <p>O cadastro da conta é feito pelo Perfis (outra equipe), que chama este endpoint
 * enviando o <b>mesmo id</b> do entregador no Perfis: assim o id é único no sistema todo
 * (Perfis, Frota, Despacho). Sem {@code id}, a Frota gera um (uso manual/testes).
 */
@Schema(name = "EntregadorRegistro")
public record EntregadorRequestDto(
    @Schema(description = "Id do entregador no Perfis (UUID). Se omitido, a Frota gera um.",
        example = "3fa85f64-5717-4562-b3fc-2c963f66afa6", nullable = true)
    UUID id,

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
    String placa,

    @Schema(description = "Documento (opcional; os dados pessoais ficam no Perfis)", example = "12345678900", nullable = true)
    String cpf
) {
}
