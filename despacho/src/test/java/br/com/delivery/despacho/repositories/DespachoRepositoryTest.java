package br.com.delivery.despacho.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import java.util.EnumSet;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Consulta da entrega atual do entregador no banco (H2 em modo PostgreSQL). */
@SpringBootTest
class DespachoRepositoryTest {

    private static final EnumSet<StatusDespacho> EM_CURSO =
        EnumSet.of(StatusDespacho.ALOCADO, StatusDespacho.COLETADO, StatusDespacho.EM_ROTA);

    @Autowired
    private DespachoRepository repository;

    private final UUID entregadorA = UUID.randomUUID();
    private final UUID entregadorB = UUID.randomUUID();

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    private Despacho salvar(UUID entregadorId, StatusDespacho status) throws InterruptedException {
        Despacho d = new Despacho();
        d.setPedidoId("ped-" + UUID.randomUUID());
        d.setEntregadorId(entregadorId);
        d.setLatitudeOrigem(-8.06);
        d.setLongitudeOrigem(-34.87);
        d.setLatitudeDestino(-8.12);
        d.setLongitudeDestino(-34.90);
        d.setDistanciaMetros(7000);
        d.setFreteCentavos(1550);
        d.setStatus(status);
        Despacho salvo = repository.save(d);
        Thread.sleep(5); // criadoEm diferente entre os registros
        return salvo;
    }

    @Test
    void devolveAEntregaEmCursoMaisRecenteDoEntregador() throws Exception {
        salvar(entregadorA, StatusDespacho.ENTREGUE);
        Despacho emRota = salvar(entregadorA, StatusDespacho.EM_ROTA);
        salvar(entregadorA, StatusDespacho.CANCELADO);
        Despacho doOutro = salvar(entregadorB, StatusDespacho.ALOCADO);

        assertThat(repository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(entregadorA, EM_CURSO))
            .get().extracting(Despacho::getId).isEqualTo(emRota.getId());
        assertThat(repository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(entregadorB, EM_CURSO))
            .get().extracting(Despacho::getId).isEqualTo(doOutro.getId());
    }

    @Test
    void entregadorSoComEntregasEncerradasNaoTemEntregaAtual() throws Exception {
        salvar(entregadorA, StatusDespacho.ENTREGUE);
        salvar(entregadorA, StatusDespacho.CANCELADO);

        assertThat(repository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(entregadorA, EM_CURSO)).isEmpty();
        assertThat(repository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(UUID.randomUUID(), EM_CURSO)).isEmpty();
    }
}
