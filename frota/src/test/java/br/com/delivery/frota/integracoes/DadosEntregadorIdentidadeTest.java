package br.com.delivery.frota.integracoes;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class DadosEntregadorIdentidadeTest {

    private static DadosEntregadorIdentidade comData(String criadoEm) {
        return new DadosEntregadorIdentidade(null, "Joao", "87999990000", "moto", null, criadoEm);
    }

    @ParameterizedTest
    @CsvSource({
        "2026-12-05T12:00:00Z,            2026-12-05T12:00:00Z",
        "2026-12-05T12:00:00.987654Z,     2026-12-05T12:00:00Z",
        "2026-12-05T12:00:00+00:00,       2026-12-05T12:00:00Z",
        "2026-12-05T09:00:00-03:00,       2026-12-05T12:00:00Z",
        "2026-12-05T12:00:00,             2026-12-05T12:00:00Z",
        "2026-12-05T12:00:00.5,           2026-12-05T12:00:00Z"
    })
    void converteADataDaIdentidadeParaUtcSemFracao(String recebido, String esperado) {
        assertThat(comData(recebido).criadoEmUtc()).isEqualTo(Instant.parse(esperado));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "ontem", "05/12/2026"})
    void dataAusenteOuInvalidaViraNulo(String recebido) {
        assertThat(comData(recebido).criadoEmUtc()).isNull();
    }
}
