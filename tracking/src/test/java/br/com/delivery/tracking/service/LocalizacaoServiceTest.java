package br.com.delivery.tracking.service;

import br.com.delivery.tracking.dto.LocalizacaoRequest;
import br.com.delivery.tracking.dto.LocalizacaoResponse;
import br.com.delivery.tracking.entity.Localizacao;
import br.com.delivery.tracking.exception.RecursoNaoEncontradoException;
import br.com.delivery.tracking.repository.LocalizacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes de unidade do LocalizacaoService: o repositório é um mock e o relógio é fixo,
 * então dá para testar as regras sem banco e sem depender do horário real.
 */
@ExtendWith(MockitoExtension.class)
class LocalizacaoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T12:00:00Z");

    @Mock
    private LocalizacaoRepository repository;

    private LocalizacaoService service;

    @BeforeEach
    void setUp() {
        service = new LocalizacaoService(repository, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    @Test
    void registrarSemHorarioUsaOHorarioAtual() {
        when(repository.save(any(Localizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalizacaoResponse resposta = service.registrar("desp-1", new LocalizacaoRequest(-8.06, -34.87, null));

        assertEquals("desp-1", resposta.despachoId());
        assertEquals(-8.06, resposta.latitude());
        assertEquals(-34.87, resposta.longitude());
        assertEquals(AGORA, resposta.registradoEm());
    }

    @Test
    void registrarComHorarioInformadoMantemOHorarioDoEntregador() {
        Instant horarioDoCelular = Instant.parse("2026-12-05T11:58:30Z");
        when(repository.save(any(Localizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        service.registrar("desp-1", new LocalizacaoRequest(-8.06, -34.87, horarioDoCelular));

        ArgumentCaptor<Localizacao> salva = ArgumentCaptor.forClass(Localizacao.class);
        verify(repository).save(salva.capture());
        assertEquals(horarioDoCelular, salva.getValue().getRegistradoEm());
        assertEquals("desp-1", salva.getValue().getDespachoId());
    }

    @Test
    void construtorPadraoUsaORelogioDoSistema() {
        LocalizacaoService servicoReal = new LocalizacaoService(repository);
        when(repository.save(any(Localizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Instant antes = Instant.now();
        LocalizacaoResponse resposta = servicoReal.registrar("desp-1", new LocalizacaoRequest(1.0, 2.0, null));
        Instant depois = Instant.now();

        assertFalse(resposta.registradoEm().isBefore(antes));
        assertFalse(resposta.registradoEm().isAfter(depois));
    }

    @Test
    void ultimaDevolveAPosicaoEncontradaNoRepositorio() {
        Localizacao maisRecente = new Localizacao("desp-1", -8.5, -34.5, AGORA);
        when(repository.findFirstByDespachoIdOrderByRegistradoEmDesc("desp-1")).thenReturn(Optional.of(maisRecente));

        LocalizacaoResponse resposta = service.ultima("desp-1");

        assertEquals(-8.5, resposta.latitude());
        assertEquals(-34.5, resposta.longitude());
        assertEquals(AGORA, resposta.registradoEm());
    }

    @Test
    void ultimaSemNenhumaPosicaoLancaRecursoNaoEncontrado() {
        when(repository.findFirstByDespachoIdOrderByRegistradoEmDesc("desp-x")).thenReturn(Optional.empty());

        RecursoNaoEncontradoException erro = assertThrows(RecursoNaoEncontradoException.class,
                () -> service.ultima("desp-x"));

        assertEquals("A última localização do despacho de Id desp-x não foi encontrada.", erro.getMessage());
    }

    @Test
    void historicoConverteTodasAsPosicoesMantendoAOrdem() {
        when(repository.findByDespachoIdOrderByRegistradoEmAsc("desp-1")).thenReturn(List.of(
                new Localizacao("desp-1", -8.1, -34.1, AGORA.minusSeconds(60)),
                new Localizacao("desp-1", -8.2, -34.2, AGORA)
        ));

        List<LocalizacaoResponse> historico = service.historico("desp-1");

        assertEquals(2, historico.size());
        assertEquals(-8.1, historico.get(0).latitude());
        assertEquals(-8.2, historico.get(1).latitude());
    }

    @Test
    void historicoDeDespachoSemPosicoesEhListaVazia() {
        when(repository.findByDespachoIdOrderByRegistradoEmAsc("desp-vazio")).thenReturn(List.of());

        assertTrue(service.historico("desp-vazio").isEmpty());
    }
}
