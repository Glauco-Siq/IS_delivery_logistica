package br.com.delivery.despacho.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.delivery.despacho.clients.CatalogoClient;
import br.com.delivery.despacho.clients.CatalogoClient.LocalRestaurante;
import br.com.delivery.despacho.clients.FrotaClient;
import br.com.delivery.despacho.clients.FrotaClient.EntregadorFrotaDTO;
import br.com.delivery.despacho.clients.GeocodingClient;
import br.com.delivery.despacho.clients.NotificacoesClient;
import br.com.delivery.despacho.clients.TrackingClient;
import br.com.delivery.despacho.entities.DTOs.CoordenadasDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.DTOs.RastreioResponseDTO;
import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import br.com.delivery.despacho.exceptions.BusinessException;
import br.com.delivery.despacho.repositories.DespachoRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DespachoServiceImplTest {

    @Mock
    private DespachoRepository despachoRepository;

    @Mock
    private FrotaClient frotaClient;

    @Mock
    private TrackingClient trackingClient;

    @Mock
    private NotificacoesClient notificacoesClient;

    @Mock
    private GeocodingClient geocodingClient;

    @Mock
    private CatalogoClient catalogoClient;

    @InjectMocks
    private DespachoServiceImpl service;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(service, "freteBaseCentavos", 500);
        ReflectionTestUtils.setField(service, "fretePorKmCentavos", 150);
    }

    @Test
    void deveCalcularFreteCorretamente() {
        FreteRequestDTO req = new FreteRequestDTO(-8.8829, -36.4966, -8.8910, -36.4820);

        FreteResponseDTO res = service.calcularFrete(req);

        assertEquals(1840, res.distanciaMetros());
        assertEquals(776, res.freteCentavos());
    }

    @Test
    void deveAlocarDespachoComSucesso() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        UUID despachoId = UUID.randomUUID();

        DespachoRequestDTO req = new DespachoRequestDTO(
            pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1"
        );

        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(
            List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL"))
        );
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> {
            Despacho d = inv.getArgument(0);
            d.setId(despachoId);
            return d;
        });

        DespachoResponseDTO res = service.alocarDespacho(req);

        assertEquals(despachoId, res.id());
        assertEquals(entregadorId, res.entregadorId());
        assertEquals(StatusDespacho.ALOCADO, res.status());
        verify(trackingClient).criarRastreio(despachoId, pedidoId, entregadorId);
    }

    @Test
    void deveGarantirIdempotenciaQuandoPedidoJaFoiAlocado() {
        String pedidoId = "ped-" + UUID.randomUUID();
        Despacho existente = new Despacho();
        existente.setId(UUID.randomUUID());
        existente.setPedidoId(pedidoId);
        existente.setStatus(StatusDespacho.ALOCADO);

        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.of(existente));

        DespachoRequestDTO req = new DespachoRequestDTO(
            pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1"
        );

        DespachoResponseDTO res = service.alocarDespacho(req);

        assertEquals(existente.getId(), res.id());
        verifyNoInteractions(frotaClient, trackingClient);
        verify(despachoRepository, never()).save(any());
    }

    @Test
    void deveTentarProximoEntregadorEmCasoDeConcorrenciaNaFrota() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID primeiroId = UUID.randomUUID();
        UUID segundoId = UUID.randomUUID();

        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(
            new EntregadorFrotaDTO(primeiroId, "Entregador 1", "DISPONIVEL"),
            new EntregadorFrotaDTO(segundoId, "Entregador 2", "DISPONIVEL")
        ));
        when(frotaClient.atualizarStatus(primeiroId, "OCUPADO")).thenReturn(false); // 409 Conflict
        when(frotaClient.atualizarStatus(segundoId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.alocarDespacho(
            new DespachoRequestDTO(pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1")
        );

        assertEquals(segundoId, res.entregadorId());
    }

    @Test
    void deveLancar422QuandoNaoHouverEntregadorDisponivel() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(List.of());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.alocarDespacho(new DespachoRequestDTO(pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1"))
        );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        verifyNoInteractions(trackingClient);
    }

    @Test
    void deveCancelarDespachoELiberarEntregadorNaFrota() {
        UUID despachoId = UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();

        Despacho despacho = new Despacho();
        despacho.setId(despachoId);
        despacho.setEntregadorId(entregadorId);
        despacho.setStatus(StatusDespacho.ALOCADO);

        when(despachoRepository.findById(despachoId)).thenReturn(Optional.of(despacho));
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.cancelarDespacho(despachoId);

        assertEquals(StatusDespacho.CANCELADO, res.status());
        verify(frotaClient).atualizarStatus(entregadorId, "DISPONIVEL");
    }

    @Test
    void deveLancar409AoTentarCancelarDespachoJaCancelado() {
        UUID despachoId = UUID.randomUUID();
        Despacho despacho = new Despacho();
        despacho.setId(despachoId);
        despacho.setStatus(StatusDespacho.CANCELADO);

        when(despachoRepository.findById(despachoId)).thenReturn(Optional.of(despacho));

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.cancelarDespacho(despachoId)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verifyNoInteractions(frotaClient);
    }

    @Test
    void deveCobrarSoATaxaBaseQuandoOrigemEDestinoSaoIguais() {
        FreteResponseDTO res = service.calcularFrete(new FreteRequestDTO(-8.8829, -36.4966, -8.8829, -36.4966));

        assertEquals(0, res.distanciaMetros());
        assertEquals(500, res.freteCentavos());
    }

    @Test
    void deveSalvarODespachoComDistanciaFreteECoordenadas() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();

        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(
            List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL"))
        );
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        service.alocarDespacho(new DespachoRequestDTO(pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1"));

        ArgumentCaptor<Despacho> salvo = ArgumentCaptor.forClass(Despacho.class);
        verify(despachoRepository).save(salvo.capture());
        Despacho d = salvo.getValue();
        assertEquals(pedidoId, d.getPedidoId());
        assertEquals("cliente-1", d.getClienteId());
        assertEquals(entregadorId, d.getEntregadorId());
        assertEquals(-8.8829, d.getLatitudeOrigem());
        assertEquals(-36.4966, d.getLongitudeOrigem());
        assertEquals(-8.8910, d.getLatitudeDestino());
        assertEquals(-36.4820, d.getLongitudeDestino());
        assertEquals(1840, d.getDistanciaMetros());
        assertEquals(776, d.getFreteCentavos());
        assertEquals(StatusDespacho.ALOCADO, d.getStatus());
    }

    @Test
    void deveLancar422QuandoTodosOsEntregadoresForamPegosPorOutroDespacho() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(
            new EntregadorFrotaDTO(UUID.randomUUID(), "Entregador 1", "DISPONIVEL"),
            new EntregadorFrotaDTO(UUID.randomUUID(), "Entregador 2", "DISPONIVEL")
        ));
        when(frotaClient.atualizarStatus(any(UUID.class), eq("OCUPADO"))).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.alocarDespacho(new DespachoRequestDTO(pedidoId, -8.8829, -36.4966, -8.8910, -36.4820, "cliente-1"))
        );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        verify(frotaClient, times(2)).atualizarStatus(any(UUID.class), eq("OCUPADO"));
        verify(despachoRepository, never()).save(any());
        verifyNoInteractions(trackingClient);
    }

    @Test
    void deveConsultarDespachoPorId() {
        UUID despachoId = UUID.randomUUID();
        Despacho despacho = new Despacho();
        despacho.setId(despachoId);
        despacho.setStatus(StatusDespacho.ALOCADO);
        when(despachoRepository.findById(despachoId)).thenReturn(Optional.of(despacho));

        DespachoResponseDTO res = service.consultarDespacho(despachoId);

        assertEquals(despachoId, res.id());
        assertEquals(StatusDespacho.ALOCADO, res.status());
    }

    @Test
    void deveLancar404AoConsultarDespachoInexistente() {
        UUID despachoId = UUID.randomUUID();
        when(despachoRepository.findById(despachoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.consultarDespacho(despachoId)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("Despacho não encontrado", ex.getMessage());
    }

    @Test
    void deveConsultarDespachoPeloPedido() {
        String pedidoId = "ped-" + UUID.randomUUID();
        Despacho despacho = new Despacho();
        despacho.setId(UUID.randomUUID());
        despacho.setPedidoId(pedidoId);
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.of(despacho));

        DespachoResponseDTO res = service.consultarPorPedidoId(pedidoId);

        assertEquals(pedidoId, res.pedidoId());
    }

    @Test
    void deveLancar404QuandoPedidoNaoTemDespacho() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.consultarPorPedidoId(pedidoId)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("Despacho não encontrado para o pedido informado", ex.getMessage());
    }

    @Test
    void deveLancar404AoCancelarDespachoInexistente() {
        UUID despachoId = UUID.randomUUID();
        when(despachoRepository.findById(despachoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.cancelarDespacho(despachoId)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verifyNoInteractions(frotaClient);
    }

    @Test
    void deveLancar409AoTentarCancelarDespachoJaEntregue() {
        UUID despachoId = UUID.randomUUID();
        Despacho despacho = new Despacho();
        despacho.setId(despachoId);
        despacho.setStatus(StatusDespacho.ENTREGUE);
        when(despachoRepository.findById(despachoId)).thenReturn(Optional.of(despacho));

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.cancelarDespacho(despachoId)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(despachoRepository, never()).save(any());
        verifyNoInteractions(frotaClient);
    }

    private Despacho despachoComStatus(UUID id, StatusDespacho status) {
        Despacho despacho = new Despacho();
        despacho.setId(id);
        despacho.setPedidoId("ped-1");
        despacho.setClienteId("cliente-1");
        despacho.setEntregadorId(UUID.randomUUID());
        despacho.setStatus(status);
        return despacho;
    }

    @Test
    void deveAvancarDeAlocadoParaColetadoSemChamarOutrosServicos() {
        UUID id = UUID.randomUUID();
        when(despachoRepository.findById(id)).thenReturn(Optional.of(despachoComStatus(id, StatusDespacho.ALOCADO)));
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.atualizarStatus(id, StatusDespacho.COLETADO);

        assertEquals(StatusDespacho.COLETADO, res.status());
        verifyNoInteractions(frotaClient, notificacoesClient);
    }

    @Test
    void aoEntregarDeveLiberarOEntregadorEAvisarNotificacoes() {
        UUID id = UUID.randomUUID();
        Despacho despacho = despachoComStatus(id, StatusDespacho.EM_ROTA);
        when(despachoRepository.findById(id)).thenReturn(Optional.of(despacho));
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.atualizarStatus(id, StatusDespacho.ENTREGUE);

        assertEquals(StatusDespacho.ENTREGUE, res.status());
        verify(frotaClient).atualizarStatus(despacho.getEntregadorId(), "DISPONIVEL");
        verify(notificacoesClient).publicarEntregaConcluida(
            eq("ped-1"), eq("cliente-1"), eq(despacho.getEntregadorId()), any(Instant.class));
    }

    @Test
    void repetirOMesmoStatusNaoRepeteEfeitos() {
        UUID id = UUID.randomUUID();
        when(despachoRepository.findById(id)).thenReturn(Optional.of(despachoComStatus(id, StatusDespacho.ENTREGUE)));

        DespachoResponseDTO res = service.atualizarStatus(id, StatusDespacho.ENTREGUE);

        assertEquals(StatusDespacho.ENTREGUE, res.status());
        verify(despachoRepository, never()).save(any());
        verifyNoInteractions(frotaClient, notificacoesClient);
    }

    @Test
    void naoDeveVoltarStatus() {
        UUID id = UUID.randomUUID();
        when(despachoRepository.findById(id)).thenReturn(Optional.of(despachoComStatus(id, StatusDespacho.EM_ROTA)));

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.atualizarStatus(id, StatusDespacho.COLETADO)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(despachoRepository, never()).save(any());
    }

    @Test
    void naoDeveMudarDespachoCancelado() {
        UUID id = UUID.randomUUID();
        when(despachoRepository.findById(id)).thenReturn(Optional.of(despachoComStatus(id, StatusDespacho.CANCELADO)));

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.atualizarStatus(id, StatusDespacho.ENTREGUE)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verifyNoInteractions(frotaClient, notificacoesClient);
    }

    @Test
    void naoDeveAceitarCancelarOuAlocarPeloPatchDeStatus() {
        UUID id = UUID.randomUUID();

        for (StatusDespacho proibido : List.of(StatusDespacho.CANCELADO, StatusDespacho.ALOCADO, StatusDespacho.PENDENTE)) {
            BusinessException ex = assertThrows(BusinessException.class, () ->
                service.atualizarStatus(id, proibido)
            );
            assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        }
        verifyNoInteractions(despachoRepository);
    }

    @Test
    void deveLancar404AoAtualizarStatusDeDespachoInexistente() {
        UUID id = UUID.randomUUID();
        when(despachoRepository.findById(id)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.atualizarStatus(id, StatusDespacho.COLETADO)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    // Origem e destino a ~1840 m (mesmas coordenadas dos testes de frete)
    private Despacho despachoParaRastreio(StatusDespacho status) {
        Despacho despacho = new Despacho();
        despacho.setId(UUID.randomUUID());
        despacho.setPedidoId("ped-1");
        despacho.setEntregadorId(UUID.randomUUID());
        despacho.setLatitudeOrigem(-8.8829);
        despacho.setLongitudeOrigem(-36.4966);
        despacho.setLatitudeDestino(-8.8910);
        despacho.setLongitudeDestino(-36.4820);
        despacho.setDistanciaMetros(1840);
        despacho.setStatus(status);
        return despacho;
    }

    @Test
    void rastreioEmRotaCalculaProgressoETempoPelaUltimaPosicao() {
        ReflectionTestUtils.setField(service, "velocidadeMediaKmh", 25.0);
        Despacho despacho = despachoParaRastreio(StatusDespacho.EM_ROTA);
        when(despachoRepository.findByPedidoId("ped-1")).thenReturn(Optional.of(despacho));
        when(frotaClient.buscarNomeEntregador(despacho.getEntregadorId())).thenReturn("Carlos");
        // Ponto no meio do caminho entre origem e destino
        when(trackingClient.ultimaPosicao(despacho.getId(), "Bearer abc")).thenReturn(Optional.of(
            new TrackingClient.Posicao(-8.88695, -36.4893, Instant.parse("2026-12-05T20:00:00Z"))));

        RastreioResponseDTO r = service.rastrearPorPedido("ped-1", "Bearer abc");

        assertEquals("Carlos", r.entregadorNome());
        assertEquals("saiu_para_entrega", r.statusPedido());
        assertEquals(-8.88695, r.latitudeAtual());
        assertTrue(r.progresso() > 0.4 && r.progresso() < 0.6, "progresso " + r.progresso());
        assertTrue(r.distanciaRestanteMetros() > 800 && r.distanciaRestanteMetros() < 1000);
        // ~920 m a 25 km/h (~417 m/min) = 3 minutos
        assertEquals(3, r.etaMin());
        // O token de quem acompanha vai para o Tracking; a Frota é chamada sem ele
        verify(trackingClient).ultimaPosicao(despacho.getId(), "Bearer abc");
        verify(frotaClient).buscarNomeEntregador(despacho.getEntregadorId());
    }

    @Test
    void rastreioAlocadoAindaNaoSaiu() {
        Despacho despacho = despachoParaRastreio(StatusDespacho.ALOCADO);
        when(despachoRepository.findByPedidoId("ped-1")).thenReturn(Optional.of(despacho));
        when(trackingClient.ultimaPosicao(despacho.getId(), null)).thenReturn(Optional.empty());

        RastreioResponseDTO r = service.rastrearPorPedido("ped-1", null);

        assertEquals("em_preparo", r.statusPedido());
        assertEquals(0.0, r.progresso());
        assertEquals(1840, r.distanciaRestanteMetros());
        assertTrue(r.etaMin() > 0);
        assertNull(r.entregadorNome());
        assertNull(r.latitudeAtual());
    }

    @Test
    void rastreioEntregueEstaCompletoSemConsultarTracking() {
        Despacho despacho = despachoParaRastreio(StatusDespacho.ENTREGUE);
        when(despachoRepository.findByPedidoId("ped-1")).thenReturn(Optional.of(despacho));

        RastreioResponseDTO r = service.rastrearPorPedido("ped-1", null);

        assertEquals("entregue", r.statusPedido());
        assertEquals(1.0, r.progresso());
        assertEquals(0, r.etaMin());
        verifyNoInteractions(trackingClient);
    }

    @Test
    void rastreioCanceladoNaoTemTempoEstimado() {
        Despacho despacho = despachoParaRastreio(StatusDespacho.CANCELADO);
        when(despachoRepository.findByPedidoId("ped-1")).thenReturn(Optional.of(despacho));

        RastreioResponseDTO r = service.rastrearPorPedido("ped-1", null);

        assertEquals("cancelado", r.statusPedido());
        assertEquals(0, r.etaMin());
        verifyNoInteractions(trackingClient);
    }

    @Test
    void rastreioDePedidoSemDespachoDa404() {
        when(despachoRepository.findByPedidoId("ped-x")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.rastrearPorPedido("ped-x", null)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void statusDaEntregaViraStatusDoPedido() {
        assertEquals("em_preparo", DespachoServiceImpl.statusDoPedido(StatusDespacho.PENDENTE));
        assertEquals("em_preparo", DespachoServiceImpl.statusDoPedido(StatusDespacho.ALOCADO));
        assertEquals("saiu_para_entrega", DespachoServiceImpl.statusDoPedido(StatusDespacho.COLETADO));
        assertEquals("saiu_para_entrega", DespachoServiceImpl.statusDoPedido(StatusDespacho.EM_ROTA));
        assertEquals("entregue", DespachoServiceImpl.statusDoPedido(StatusDespacho.ENTREGUE));
        assertEquals("cancelado", DespachoServiceImpl.statusDoPedido(StatusDespacho.CANCELADO));
    }

    @Test
    void deveUsarOEnderecoDaLojaQuandoNaoVieremCoordenadasDeOrigem() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(geocodingClient.buscar("Rua da Loja, 100")).thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL")));
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, "Rua da Loja, 100", -8.8910, -36.4820, "cliente-1"));

        assertEquals(-8.8829, res.latitudeOrigem());
        assertEquals(-36.4966, res.longitudeOrigem());
        assertEquals(1840, res.distanciaMetros());
    }

    @Test
    void semCoordenadasNemEnderecoDeOrigemDevolve400() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(
            new DespachoRequestDTO(pedidoId, null, null, " ", -8.8910, -36.4820, null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(frotaClient, geocodingClient);
    }

    @Test
    void enderecoDeOrigemNaoEncontradoDevolve422() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(geocodingClient.buscar("Endereco que nao existe")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(
            new DespachoRequestDTO(pedidoId, null, null, "Endereco que nao existe", -8.8910, -36.4820, null)));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        verifyNoInteractions(frotaClient);
    }

    @Test
    void deveAceitarOrigemEDestinoSoPorEndereco() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(geocodingClient.buscar("Rua da Loja, 100")).thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));
        when(geocodingClient.buscar("Rua do Cliente, 120")).thenReturn(Optional.of(new CoordenadasDTO(-8.8910, -36.4820)));
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL")));
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, "Rua da Loja, 100", null, null, "Rua do Cliente, 120", null));

        assertEquals(1840, res.distanciaMetros());
        assertEquals(-8.8829, res.latitudeOrigem());
        assertEquals(-8.8910, res.latitudeDestino());
    }

    @Test
    void coordenadasDeDestinoValemMaisQueOEndereco() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL")));
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, -8.8829, -36.4966, null, -8.8910, -36.4820, "Rua do Cliente, 120", null));

        assertEquals(-8.8910, res.latitudeDestino());
        verifyNoInteractions(geocodingClient);
    }

    @Test
    void semCoordenadasNemEnderecoDeDestinoDevolve400SemOcuparEntregador() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(
            new DespachoRequestDTO(pedidoId, -8.8829, -36.4966, null, -8.8910, null, "  ", null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Informe as coordenadas ou o endereço de destino", ex.getMessage());
        verifyNoInteractions(frotaClient, geocodingClient, trackingClient);
    }

    @Test
    void freteSemOrigemDevolve400() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.calcularFrete(
            new FreteRequestDTO(null, -36.4966, null, -8.8910, -36.4820, null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Informe as coordenadas ou o endereço de origem", ex.getMessage());
        verifyNoInteractions(geocodingClient);
    }

    @Test
    void entregaAtualDoEntregadorProcuraSoEntregasEmCurso() {
        UUID entregadorId = UUID.randomUUID();
        Despacho emRota = new Despacho();
        emRota.setId(UUID.randomUUID());
        emRota.setPedidoId("ped-" + UUID.randomUUID());
        emRota.setEntregadorId(entregadorId);
        emRota.setStatus(StatusDespacho.EM_ROTA);
        when(despachoRepository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(eq(entregadorId), anyCollection()))
            .thenReturn(Optional.of(emRota));

        DespachoResponseDTO res = service.consultarEntregaAtual(entregadorId);

        assertEquals(emRota.getId(), res.id());
        assertEquals(StatusDespacho.EM_ROTA, res.status());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<java.util.Collection<StatusDespacho>> status = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(despachoRepository).findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(eq(entregadorId), status.capture());
        assertEquals(java.util.Set.of(StatusDespacho.ALOCADO, StatusDespacho.COLETADO, StatusDespacho.EM_ROTA),
            java.util.Set.copyOf(status.getValue()));
    }

    @Test
    void entregadorSemEntregaEmCursoDa404() {
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(eq(entregadorId), anyCollection()))
            .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.consultarEntregaAtual(entregadorId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("Nenhuma entrega em andamento para este entregador", ex.getMessage());
    }

    // ---------- Endereços em texto (contrato com Pedidos, Eq. 3) ----------

    private static final String END_LOJA = "Rua da Loja, 100, Centro, Garanhuns, PE";
    private static final String END_CLIENTE = "Rua do Cliente, 50, Heliopolis, Garanhuns, PE";

    @Test
    void freteAceitaEnderecosDeOrigemEDestino() {
        when(geocodingClient.buscar(END_LOJA)).thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));
        when(geocodingClient.buscar(END_CLIENTE)).thenReturn(Optional.of(new CoordenadasDTO(-8.8910, -36.4820)));

        FreteResponseDTO res = service.calcularFrete(new FreteRequestDTO(null, null, END_LOJA, null, null, END_CLIENTE));

        assertEquals(1840, res.distanciaMetros());
        assertEquals(776, res.freteCentavos());
    }

    @Test
    void freteUsaAsCoordenadasQuandoVieremJuntoComOEndereco() {
        FreteResponseDTO res = service.calcularFrete(
            new FreteRequestDTO(-8.8829, -36.4966, END_LOJA, -8.8910, -36.4820, END_CLIENTE));

        assertEquals(1840, res.distanciaMetros());
        verifyNoInteractions(geocodingClient);
    }

    @Test
    void freteSemDestinoDevolve400() {
        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.calcularFrete(new FreteRequestDTO(-8.8829, -36.4966, null, null, null, null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Informe as coordenadas ou o endereço de destino", ex.getMessage());
    }

    @Test
    void freteComEnderecoDoClienteNaoLocalizadoDevolve422() {
        when(geocodingClient.buscar("Rua que nao existe, 1")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () ->
            service.calcularFrete(new FreteRequestDTO(-8.8829, -36.4966, null, null, null, "Rua que nao existe, 1")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("Não foi possível localizar o endereço de destino", ex.getMessage());
    }

    @Test
    void despachoComEnderecoDoClienteGuardaAsCoordenadasEncontradas() {
        String pedidoId = "ped-" + UUID.randomUUID();
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(geocodingClient.buscar(END_LOJA)).thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));
        when(geocodingClient.buscar(END_CLIENTE)).thenReturn(Optional.of(new CoordenadasDTO(-8.8910, -36.4820)));
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL")));
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, END_LOJA, null, null, END_CLIENTE, "cliente-1"));

        assertEquals(-8.8910, res.latitudeDestino());
        assertEquals(-36.4820, res.longitudeDestino());
        assertEquals(1840, res.distanciaMetros());
        assertEquals(776, res.freteCentavos());
        assertEquals(StatusDespacho.ALOCADO, res.status());
    }

    @Test
    void enderecoDoClienteNaoLocalizadoNaoOcupaEntregador() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(geocodingClient.buscar("Rua que nao existe, 1")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, -8.8829, -36.4966, null, null, null, "Rua que nao existe, 1", "cliente-1")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("Não foi possível localizar o endereço de destino", ex.getMessage());
        verifyNoInteractions(frotaClient);
        verify(despachoRepository, never()).save(any());
    }

    @Test
    void despachoSemDestinoDevolve400() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, -8.8829, -36.4966, null, null, null, null, "cliente-1")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(frotaClient, geocodingClient);
    }

    @Test
    void mesmoPedidoComEnderecosNaoGeocodificaDeNovo() {
        String pedidoId = "ped-" + UUID.randomUUID();
        Despacho existente = new Despacho();
        existente.setId(UUID.randomUUID());
        existente.setPedidoId(pedidoId);
        existente.setStatus(StatusDespacho.ALOCADO);
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.of(existente));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, END_LOJA, null, null, END_CLIENTE, "cliente-1"));

        assertEquals(existente.getId(), res.id());
        verifyNoInteractions(geocodingClient, frotaClient);
    }

    // ---------- Endereço da loja vindo do Catálogo (combinado com Pedidos) ----------

    private String mockarAlocacao(String pedidoId) {
        UUID entregadorId = UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(frotaClient.listarDisponiveis()).thenReturn(List.of(new EntregadorFrotaDTO(entregadorId, "Carlos", "DISPONIVEL")));
        when(frotaClient.atualizarStatus(entregadorId, "OCUPADO")).thenReturn(true);
        when(despachoRepository.save(any(Despacho.class))).thenAnswer(inv -> inv.getArgument(0));
        return pedidoId;
    }

    @Test
    void origemPeloRestauranteIdUsaAsCoordenadasDoCatalogo() {
        String pedidoId = mockarAlocacao("ped-" + UUID.randomUUID());
        when(catalogoClient.buscarLocal("7")).thenReturn(Optional.of(new LocalRestaurante(-8.8829, -36.4966, null)));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, null, -8.8910, -36.4820, null, "cliente-1", "7"));

        assertEquals(-8.8829, res.latitudeOrigem());
        assertEquals(1840, res.distanciaMetros());
        verifyNoInteractions(geocodingClient);
    }

    @Test
    void origemPeloRestauranteIdGeocodificaOEnderecoDoCatalogo() {
        String pedidoId = mockarAlocacao("ped-" + UUID.randomUUID());
        when(catalogoClient.buscarLocal("7")).thenReturn(Optional.of(
            new LocalRestaurante(null, null, "Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE")));
        when(geocodingClient.buscar("Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE"))
            .thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));

        DespachoResponseDTO res = service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, null, -8.8910, -36.4820, null, "cliente-1", "7"));

        assertEquals(-36.4966, res.longitudeOrigem());
        assertEquals(776, res.freteCentavos());
    }

    @Test
    void restauranteDesconhecidoNoCatalogoDevolve422SemOcuparEntregador() {
        String pedidoId = "ped-" + UUID.randomUUID();
        when(despachoRepository.findByPedidoId(pedidoId)).thenReturn(Optional.empty());
        when(catalogoClient.buscarLocal("999")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.alocarDespacho(new DespachoRequestDTO(
            pedidoId, null, null, null, -8.8910, -36.4820, null, "cliente-1", "999")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("Restaurante não encontrado no Catálogo", ex.getMessage());
        verifyNoInteractions(frotaClient);
    }

    @Test
    void catalogoSemEnderecoDoRestauranteDevolve422() {
        when(catalogoClient.buscarLocal("7")).thenReturn(Optional.of(new LocalRestaurante(null, null, null)));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.calcularFrete(
            new FreteRequestDTO(null, null, null, -8.8910, -36.4820, null, "7")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("O Catálogo não informou o endereço do restaurante", ex.getMessage());
    }

    @Test
    void enderecoDaLojaNoPedidoTemPrioridadeSobreOCatalogo() {
        when(geocodingClient.buscar("Rua da Loja, 1")).thenReturn(Optional.of(new CoordenadasDTO(-8.8829, -36.4966)));

        FreteResponseDTO res = service.calcularFrete(
            new FreteRequestDTO(null, null, "Rua da Loja, 1", -8.8910, -36.4820, null, "7"));

        assertEquals(1840, res.distanciaMetros());
        verifyNoInteractions(catalogoClient);
    }

    @Test
    void fretePeloRestauranteIdNoCheckout() {
        when(catalogoClient.buscarLocal("7")).thenReturn(Optional.of(new LocalRestaurante(-8.8829, -36.4966, null)));
        when(geocodingClient.buscar("Rua do Cliente, 50, Garanhuns, PE")).thenReturn(Optional.of(new CoordenadasDTO(-8.8910, -36.4820)));

        FreteResponseDTO res = service.calcularFrete(
            new FreteRequestDTO(null, null, null, null, null, "Rua do Cliente, 50, Garanhuns, PE", "7"));

        assertEquals(1840, res.distanciaMetros());
        assertEquals(776, res.freteCentavos());
    }
}
