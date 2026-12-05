package br.com.delivery.frota.entities;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.entities.DTOs.mappers.EntregadorMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EntregadorMapperTest {

    private final EntregadorMapper mapper = new EntregadorMapper();

    @Test
    void devolveNullParaEntidadeNula() {
        assertThat(mapper.entityToResponseDto(null)).isNull();
    }

    @Test
    void mapeiaTodosOsCamposSemExporCpf() {
        Entregador entregador = new Entregador();
        entregador.setId(UUID.randomUUID());
        entregador.setCpf("12345678900");
        entregador.setNome("Carlos");
        entregador.setTelefone("81999990000");
        entregador.setTipoVeiculo("moto");
        entregador.setPlaca("ABC1D23");
        entregador.setStatusEntregador(StatusEntregador.OCUPADO);
        entregador.setCriadoEm(Instant.parse("2026-11-24T14:30:00Z"));

        EntregadorResponse response = mapper.entityToResponseDto(entregador);

        assertThat(response).isEqualTo(new EntregadorResponse(
            entregador.getId(), "Carlos", "81999990000", "moto", "ABC1D23",
            StatusEntregador.OCUPADO, Instant.parse("2026-11-24T14:30:00Z")));
    }

    @Test
    void prePersistPreencheCriadoEmEStatusPadrao() {
        Entregador entregador = new Entregador();

        entregador.antesDeCriar();

        assertThat(entregador.getId()).isNotNull();
        assertThat(entregador.getCriadoEm()).isNotNull();
        assertThat(entregador.getStatusEntregador()).isEqualTo(StatusEntregador.DISPONIVEL);
    }

    @Test
    void prePersistNaoSobrescreveValoresInformados() {
        Instant criadoEm = Instant.parse("2026-01-01T00:00:00Z");
        UUID idPerfis = UUID.randomUUID();
        Entregador entregador = new Entregador();
        entregador.setId(idPerfis);
        entregador.setCriadoEm(criadoEm);
        entregador.setStatusEntregador(StatusEntregador.INATIVO);

        entregador.antesDeCriar();

        assertThat(entregador.getId()).isEqualTo(idPerfis);
        assertThat(entregador.getCriadoEm()).isEqualTo(criadoEm);
        assertThat(entregador.getStatusEntregador()).isEqualTo(StatusEntregador.INATIVO);
    }
}
