package br.com.delivery.frota.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.Entregador;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class EntregadorRepositoryTest {

    @Autowired
    private EntregadorRepository repository;

    @Autowired
    private EntityManager em;

    private Entregador novo(String telefone, StatusEntregador status) {
        Entregador e = new Entregador();
        e.setNome("Carlos");
        e.setTelefone(telefone);
        e.setTipoVeiculo("moto");
        e.setStatusEntregador(status);
        return e;
    }

    @Test
    void gravaStatusComoTextoECriadoEm() {
        Entregador salvo = repository.saveAndFlush(novo("81900000001", StatusEntregador.OCUPADO));
        em.clear();

        Object statusNoBanco = em.createNativeQuery("select status_entregador from entregador where id = ?1")
            .setParameter(1, salvo.getId())
            .getSingleResult();

        assertThat(statusNoBanco).isEqualTo("OCUPADO");
        assertThat(repository.findById(salvo.getId()).orElseThrow().getCriadoEm()).isNotNull();
    }

    @Test
    void gravaComOIdInformadoOuGeraUm() {
        java.util.UUID idPerfis = java.util.UUID.randomUUID();
        Entregador comId = novo("81900000001", StatusEntregador.DISPONIVEL);
        comId.setId(idPerfis);

        repository.saveAndFlush(comId);
        Entregador semId = repository.saveAndFlush(novo("81900000002", StatusEntregador.DISPONIVEL));

        assertThat(repository.existsById(idPerfis)).isTrue();
        assertThat(semId.getId()).isNotNull();
    }

    @Test
    void filtraPorStatus() {
        repository.save(novo("81900000001", StatusEntregador.DISPONIVEL));
        repository.save(novo("81900000002", StatusEntregador.OCUPADO));
        repository.save(novo("81900000003", StatusEntregador.DISPONIVEL));

        assertThat(repository.findByStatusEntregador(StatusEntregador.DISPONIVEL)).hasSize(2);
        assertThat(repository.findByStatusEntregador(StatusEntregador.INATIVO)).isEmpty();
    }

    @Test
    void telefoneDeOutroEntregadorIgnoraOProprio() {
        Entregador a = repository.save(novo("81900000001", StatusEntregador.DISPONIVEL));
        Entregador b = repository.save(novo("81900000002", StatusEntregador.DISPONIVEL));

        assertThat(repository.existsByTelefoneAndIdNot("81900000001", a.getId())).isFalse();
        assertThat(repository.existsByTelefoneAndIdNot("81900000001", b.getId())).isTrue();
    }

    @Test
    void bancoImpedeTelefoneDuplicado() {
        repository.saveAndFlush(novo("81900000001", StatusEntregador.DISPONIVEL));

        assertThatThrownBy(() -> repository.saveAndFlush(novo("81900000001", StatusEntregador.DISPONIVEL)))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    /** Duas alocações simultâneas: a segunda gravação com versão antiga é recusada. */
    @Test
    void versaoImpedeAlteracaoConcorrente() {
        Entregador salvo = repository.saveAndFlush(novo("81900000001", StatusEntregador.DISPONIVEL));
        em.clear();

        Entregador copiaDesatualizada = new Entregador();
        copiaDesatualizada.setId(salvo.getId());
        copiaDesatualizada.setNome(salvo.getNome());
        copiaDesatualizada.setTelefone(salvo.getTelefone());
        copiaDesatualizada.setTipoVeiculo(salvo.getTipoVeiculo());
        copiaDesatualizada.setCriadoEm(salvo.getCriadoEm());
        copiaDesatualizada.setVersao(salvo.getVersao());
        copiaDesatualizada.setStatusEntregador(StatusEntregador.OCUPADO);

        Entregador atual = repository.findById(salvo.getId()).orElseThrow();
        atual.setStatusEntregador(StatusEntregador.OCUPADO);
        repository.saveAndFlush(atual);
        em.clear();

        assertThatThrownBy(() -> repository.saveAndFlush(copiaDesatualizada))
            .isInstanceOfAny(OptimisticLockException.class,
                org.springframework.orm.ObjectOptimisticLockingFailureException.class);
    }
}
