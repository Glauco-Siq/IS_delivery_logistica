package br.com.delivery.frota.entities.DTOs;

import br.com.delivery.frota.StatusEntregador;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Corpo do {@code PATCH /entregadores/{id}/status} (RF-FRO-05).
 *
 * <p>Aceita os dois formatos:
 * <ul>
 *   <li>objeto: {@code {"status": "ocupado"}};</li>
 *   <li>texto puro: {@code "OCUPADO"} — formato usado hoje pelo {@code FrotaClient} do Despacho.</li>
 * </ul>
 */
@Schema(name = "AlteracaoStatus", description = "Aceita {\"status\": \"ocupado\"} ou apenas \"ocupado\"")
public record AlteracaoStatusRequest(
    @Schema(example = "ocupado", allowableValues = {"disponivel", "ocupado", "inativo"})
    @NotNull(message = "O status e obrigatorio. Valores aceitos: disponivel, ocupado, inativo")
    StatusEntregador status
) {

    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public AlteracaoStatusRequest(@JsonProperty("status") StatusEntregador status) {
        this.status = status;
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static AlteracaoStatusRequest deTexto(String status) {
        return new AlteracaoStatusRequest(StatusEntregador.fromValue(status));
    }
}
