package br.com.delivery.despacho.exceptions;

public record ErrorResponseDTO(
    boolean erro,
    String mensagem
) {}
