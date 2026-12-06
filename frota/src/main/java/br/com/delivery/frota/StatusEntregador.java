package br.com.delivery.frota;

import br.com.delivery.frota.exceptions.StatusInvalidoException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Status do entregador (RF-FRO-02 e RF-FRO-05).
 *
 * <p>No JSON trafega em minúsculo ({@code disponivel}, {@code ocupado}, {@code inativo}),
 * como definido no documento de requisitos. Na entrada aceita qualquer caixa,
 * porque o Despacho envia {@code DISPONIVEL} / {@code OCUPADO}.
 */
public enum StatusEntregador {
    DISPONIVEL("disponivel"),
    OCUPADO("ocupado"),
    INATIVO("inativo");

    private final String valor;

    StatusEntregador(String valor) {
        this.valor = valor;
    }

    @JsonValue
    public String getValor() {
        return valor;
    }

    @JsonCreator
    public static StatusEntregador fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalizado = value.trim();
        return Arrays.stream(values())
            .filter(status -> status.valor.equalsIgnoreCase(normalizado))
            .findFirst()
            .orElseThrow(() -> new StatusInvalidoException(
                "Status invalido: '" + value + "'. Valores aceitos: " + valoresAceitos()));
    }

    public static String valoresAceitos() {
        return Arrays.stream(values()).map(StatusEntregador::getValor).collect(Collectors.joining(", "));
    }

    /**
     * Motivo pelo qual a transição deste status para {@code destino} é proibida,
     * ou {@code null} se ela é permitida.
     *
     * <ul>
     *   <li>RN-01: só entregador disponível pode ser alocado (ocupado → ocupado é conflito);</li>
     *   <li>RN-07: entregador inativo não pode ser alocado;</li>
     *   <li>RF-FRO-06: entregador em entrega não pode ser inativado, senão o despacho
     *       em andamento o reativaria ao ser concluído.</li>
     * </ul>
     */
    public String motivoTransicaoProibida(StatusEntregador destino) {
        if (this == OCUPADO && destino == OCUPADO) {
            return "Entregador ja esta ocupado com outra entrega.";
        }
        if (this == OCUPADO && destino == INATIVO) {
            return "Entregador esta em entrega e nao pode ser inativado. Conclua ou cancele o despacho antes.";
        }
        if (this == INATIVO && destino == OCUPADO) {
            return "Entregador inativo nao pode receber entregas.";
        }
        return null;
    }
}
