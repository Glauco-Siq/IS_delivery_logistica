package br.com.delivery.despacho.exceptions;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Formato de todos os erros")
public record ErrorResponseDTO(
    @Schema(example = "true")
    boolean erro,
    @Schema(description = "Mensagem em português, pronta para mostrar", example = "Despacho não encontrado")
    String mensagem
) {}
