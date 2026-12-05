package br.com.delivery.frota;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.delivery.frota.exceptions.StatusInvalidoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StatusEntregadorTest {

    @ParameterizedTest
    @CsvSource({
        "disponivel, DISPONIVEL",
        "DISPONIVEL, DISPONIVEL",
        "' Ocupado ', OCUPADO",
        "inativo, INATIVO"
    })
    void fromValueAceitaQualquerCaixaEEspacos(String entrada, StatusEntregador esperado) {
        assertThat(StatusEntregador.fromValue(entrada)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void fromValueDevolveNullParaVazio(String entrada) {
        assertThat(StatusEntregador.fromValue(entrada)).isNull();
    }

    @Test
    void fromValueRejeitaStatusInexistenteListandoOsAceitos() {
        assertThatThrownBy(() -> StatusEntregador.fromValue("ferias"))
            .isInstanceOf(StatusInvalidoException.class)
            .hasMessageContaining("ferias")
            .hasMessageContaining("disponivel, ocupado, inativo");
    }

    @Test
    void valorNoJsonEhMinusculo() {
        assertThat(StatusEntregador.DISPONIVEL.getValor()).isEqualTo("disponivel");
        assertThat(StatusEntregador.OCUPADO.getValor()).isEqualTo("ocupado");
        assertThat(StatusEntregador.INATIVO.getValor()).isEqualTo("inativo");
    }

    @ParameterizedTest(name = "{0} -> {1} permitido")
    @CsvSource({
        "DISPONIVEL, DISPONIVEL",
        "DISPONIVEL, OCUPADO",
        "DISPONIVEL, INATIVO",
        "OCUPADO, DISPONIVEL",
        "INATIVO, DISPONIVEL",
        "INATIVO, INATIVO"
    })
    void transicoesPermitidas(StatusEntregador atual, StatusEntregador destino) {
        assertThat(atual.motivoTransicaoProibida(destino)).isNull();
    }

    @ParameterizedTest(name = "{0} -> {1} proibido")
    @CsvSource({
        "OCUPADO, OCUPADO, ja esta ocupado",
        "OCUPADO, INATIVO, em entrega",
        "INATIVO, OCUPADO, inativo nao pode"
    })
    void transicoesProibidas(StatusEntregador atual, StatusEntregador destino, String trechoMotivo) {
        assertThat(atual.motivoTransicaoProibida(destino)).contains(trechoMotivo);
    }
}
