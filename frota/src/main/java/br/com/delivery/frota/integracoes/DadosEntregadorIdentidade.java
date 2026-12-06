package br.com.delivery.frota.integracoes;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Resposta de {@code GET /v1/integracoes/logistica/entregadores/{id}} do Perfis:
 * somente os dados cadastrais mínimos combinados com a Identidade (sem CPF, CNH ou status).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DadosEntregadorIdentidade(
    UUID id,
    String nome,
    String telefone,
    String veiculo,
    String placa,
    String criadoEm
) {

    /**
     * Data de criação do perfil na Identidade, em UTC e sem frações de segundo (padrão da Frota).
     * Aceita "2026-12-05T12:00:00Z", "+00:00" e data sem fuso (tratada como UTC);
     * devolve {@code null} se não vier ou não for uma data válida.
     */
    public Instant criadoEmUtc() {
        if (criadoEm == null || criadoEm.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(criadoEm).toInstant().truncatedTo(ChronoUnit.SECONDS);
        } catch (DateTimeParseException semFuso) {
            try {
                return LocalDateTime.parse(criadoEm).toInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
            } catch (DateTimeParseException invalida) {
                return null;
            }
        }
    }
}
