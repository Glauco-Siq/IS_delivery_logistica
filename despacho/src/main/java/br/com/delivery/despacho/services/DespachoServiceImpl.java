package br.com.delivery.despacho.services;

import br.com.delivery.despacho.clients.CatalogoClient;
import br.com.delivery.despacho.clients.CatalogoClient.LocalRestaurante;
import br.com.delivery.despacho.clients.FrotaClient;
import br.com.delivery.despacho.clients.FrotaClient.EntregadorFrotaDTO;
import br.com.delivery.despacho.clients.GeocodingClient;
import br.com.delivery.despacho.clients.NotificacoesClient;
import br.com.delivery.despacho.clients.TrackingClient;
import br.com.delivery.despacho.clients.TrackingClient.Posicao;
import br.com.delivery.despacho.entities.DTOs.*;
import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import br.com.delivery.despacho.exceptions.BusinessException;
import br.com.delivery.despacho.repositories.DespachoRepository;
import br.com.delivery.despacho.services.utils.Haversine;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@RequiredArgsConstructor
public class DespachoServiceImpl implements DespachoService{
    private final DespachoRepository despachoRepository;
    private final FrotaClient frotaClient;
    private final TrackingClient trackingClient;
    private final NotificacoesClient notificacoesClient;
    private final GeocodingClient geocodingClient;
    private final CatalogoClient catalogoClient;

    /** Status que podem ser definidos pelo PATCH de status; cancelar tem rota própria. */
    private static final EnumSet<StatusDespacho> STATUS_DE_ANDAMENTO =
        EnumSet.of(StatusDespacho.COLETADO, StatusDespacho.EM_ROTA, StatusDespacho.ENTREGUE);

    /** Status em que o entregador ainda está com a entrega. */
    private static final EnumSet<StatusDespacho> ENTREGA_EM_CURSO =
        EnumSet.of(StatusDespacho.ALOCADO, StatusDespacho.COLETADO, StatusDespacho.EM_ROTA);

    @Value("${frete.base-centavos}")
    private int freteBaseCentavos;

    @Value("${frete.por-km-centavos}")
    private int fretePorKmCentavos;

    /** Velocidade média usada no tempo estimado de chegada. */
    @Value("${rastreio.velocidade-media-kmh:25}")
    private double velocidadeMediaKmh;

    public record ResultadoAlocacao(DespachoResponseDTO despacho, boolean criadoAgora) {}
    @Override
    public FreteResponseDTO calcularFrete(FreteRequestDTO dto) {
        CoordenadasDTO origem = resolverOrigem(dto.latitudeOrigem(), dto.longitudeOrigem(), dto.enderecoOrigem(), dto.restauranteId());
        CoordenadasDTO destino = resolverPonto(dto.latitudeDestino(), dto.longitudeDestino(), dto.enderecoDestino(), "destino");
        Integer distanciaMetros = Haversine.calcularDistanciaMetros(origem.latitude(), origem.longitude(), destino.latitude(), destino.longitude());
        int freteCentavos = calcularValorFreteCentavos(distanciaMetros);
        return new FreteResponseDTO(distanciaMetros, freteCentavos);
    }

    @Override
    @Transactional
    public DespachoResponseDTO alocarDespacho(DespachoRequestDTO dto) {
        Optional<Despacho> existente = despachoRepository.findByPedidoId(dto.pedidoId());
        if (existente.isPresent()) {
            return DespachoResponseDTO.fromEntity(existente.get());
        }

        // Endereços primeiro: um endereço não localizado (422) não deve ocupar entregador na Frota
        CoordenadasDTO origem = resolverOrigem(dto.latitudeOrigem(), dto.longitudeOrigem(), dto.enderecoOrigem(), dto.restauranteId());
        CoordenadasDTO destino = resolverPonto(dto.latitudeDestino(), dto.longitudeDestino(), dto.enderecoDestino(), "destino");
        Integer distanciaMetros = Haversine.calcularDistanciaMetros(origem.latitude(), origem.longitude(), destino.latitude(), destino.longitude());

        int freteCentavos = calcularValorFreteCentavos(distanciaMetros);
        List<EntregadorFrotaDTO> disponiveis = frotaClient.listarDisponiveis();
        if (disponiveis.isEmpty()) {
            throw new BusinessException(
                "Nenhum entregador disponível no momento",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        UUID entregadorAlocadoId = null;
        for (EntregadorFrotaDTO candidato : disponiveis) {
            if (frotaClient.atualizarStatus(candidato.id(), "OCUPADO")) {
                entregadorAlocadoId = candidato.id();
                break;
            }
        }
        if (entregadorAlocadoId == null) {
            throw new BusinessException(
                "Nenhum entregador disponível no momento",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        Despacho despacho = new Despacho();
        despacho.setPedidoId(dto.pedidoId());
        despacho.setClienteId(dto.clienteId());
        despacho.setEntregadorId(entregadorAlocadoId);
        despacho.setLatitudeOrigem(origem.latitude());
        despacho.setLongitudeOrigem(origem.longitude());
        despacho.setLatitudeDestino(destino.latitude());
        despacho.setLongitudeDestino(destino.longitude());
        despacho.setDistanciaMetros(distanciaMetros);
        despacho.setFreteCentavos(freteCentavos);
        despacho.setStatus(StatusDespacho.ALOCADO);

        Despacho salvo = despachoRepository.save(despacho);

        trackingClient.criarRastreio(salvo.getId(), salvo.getPedidoId(), salvo.getEntregadorId());

        return DespachoResponseDTO.fromEntity(salvo);
    }

    @Override
    public DespachoResponseDTO consultarDespacho(UUID id) {
        Despacho despacho = despachoRepository.findById(id)
            .orElseThrow(() -> new BusinessException("Despacho não encontrado", HttpStatus.NOT_FOUND));
        return DespachoResponseDTO.fromEntity(despacho);
    }

    @Override
    public DespachoResponseDTO consultarPorPedidoId(String pedidoId) {
        Despacho despacho = despachoRepository.findByPedidoId(pedidoId)
            .orElseThrow(() -> new BusinessException(
                "Despacho não encontrado para o pedido informado",
                HttpStatus.NOT_FOUND
            ));
        return DespachoResponseDTO.fromEntity(despacho);
    }

    @Override
    public DespachoResponseDTO consultarEntregaAtual(UUID entregadorId) {
        Despacho despacho = despachoRepository
            .findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(entregadorId, ENTREGA_EM_CURSO)
            .orElseThrow(() -> new BusinessException(
                "Nenhuma entrega em andamento para este entregador",
                HttpStatus.NOT_FOUND
            ));
        return DespachoResponseDTO.fromEntity(despacho);
    }

    @Override
    @Transactional
    public DespachoResponseDTO cancelarDespacho(UUID id) {
        Despacho despacho = despachoRepository.findById(id)
            .orElseThrow(() -> new BusinessException("Despacho não encontrado", HttpStatus.NOT_FOUND));

        if (despacho.getStatus() == StatusDespacho.ENTREGUE || despacho.getStatus() == StatusDespacho.CANCELADO) {
            throw new BusinessException(
                "Não é possível cancelar um despacho já concluído ou cancelado",
                HttpStatus.CONFLICT
            );
        }

        despacho.setStatus(StatusDespacho.CANCELADO);
        Despacho atualizado = despachoRepository.save(despacho);

        // Libera o entregador na Frota
        frotaClient.atualizarStatus(despacho.getEntregadorId(), "DISPONIVEL");

        return DespachoResponseDTO.fromEntity(atualizado);
    }

    @Override
    @Transactional
    public DespachoResponseDTO atualizarStatus(UUID id, StatusDespacho novoStatus) {
        if (!STATUS_DE_ANDAMENTO.contains(novoStatus)) {
            throw new BusinessException(
                "Status permitidos: coletado, em_rota, entregue. Para cancelar, use PATCH /despachos/{id}/cancelar",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        Despacho despacho = despachoRepository.findById(id)
            .orElseThrow(() -> new BusinessException("Despacho não encontrado", HttpStatus.NOT_FOUND));
        StatusDespacho atual = despacho.getStatus();

        // Repetir o mesmo status não faz nada (seguro para reenvio depois de timeout)
        if (atual == novoStatus) {
            return DespachoResponseDTO.fromEntity(despacho);
        }
        if (atual == StatusDespacho.ENTREGUE || atual == StatusDespacho.CANCELADO) {
            throw new BusinessException(
                "Despacho já concluído ou cancelado não pode mudar de status",
                HttpStatus.CONFLICT
            );
        }
        // O status só anda para frente: alocado -> coletado -> em_rota -> entregue
        if (novoStatus.ordinal() < atual.ordinal()) {
            throw new BusinessException(
                "Transição inválida: " + atual.getValor() + " -> " + novoStatus.getValor(),
                HttpStatus.CONFLICT
            );
        }

        despacho.setStatus(novoStatus);
        Despacho atualizado = despachoRepository.save(despacho);

        if (novoStatus == StatusDespacho.ENTREGUE) {
            // RF-DES-09: entregador volta a ficar disponível na Frota
            frotaClient.atualizarStatus(despacho.getEntregadorId(), "DISPONIVEL");
            // Integração com a Equipe 5: e-mail de entrega concluída para o cliente
            notificacoesClient.publicarEntregaConcluida(
                despacho.getPedidoId(), despacho.getClienteId(), despacho.getEntregadorId(), Instant.now());
        }

        return DespachoResponseDTO.fromEntity(atualizado);
    }

    @Override
    @Transactional(readOnly = true)
    public RastreioResponseDTO rastrearPorPedido(String pedidoId, String authorization) {
        Despacho despacho = despachoRepository.findByPedidoId(pedidoId)
            .orElseThrow(() -> new BusinessException(
                "Despacho não encontrado para o pedido informado",
                HttpStatus.NOT_FOUND
            ));
        StatusDespacho status = despacho.getStatus();
        int total = despacho.getDistanciaMetros() != null ? despacho.getDistanciaMetros() : 0;

        // O token de quem acompanha vai só para o Tracking, que exige CLIENTE, LOJA ou ADMIN
        String nome = frotaClient.buscarNomeEntregador(despacho.getEntregadorId());

        boolean emAndamento = status == StatusDespacho.ALOCADO
            || status == StatusDespacho.COLETADO
            || status == StatusDespacho.EM_ROTA;
        Posicao posicao = emAndamento
            ? trackingClient.ultimaPosicao(despacho.getId(), authorization).orElse(null)
            : null;

        int restante;
        double progresso;
        if (status == StatusDespacho.ENTREGUE) {
            restante = 0;
            progresso = 1.0;
        } else if (status == StatusDespacho.CANCELADO) {
            restante = 0;
            progresso = 0.0;
        } else if (posicao != null && (status == StatusDespacho.COLETADO || status == StatusDespacho.EM_ROTA)) {
            restante = Haversine.calcularDistanciaMetros(
                posicao.latitude(), posicao.longitude(),
                despacho.getLatitudeDestino(), despacho.getLongitudeDestino());
            progresso = total > 0 ? Math.min(Math.max(1.0 - (double) restante / total, 0.0), 1.0) : 1.0;
        } else {
            // Ainda não saiu (ou sem posição): falta o trajeto todo
            restante = total;
            progresso = 0.0;
        }

        return new RastreioResponseDTO(
            despacho.getId(),
            despacho.getPedidoId(),
            status,
            statusDoPedido(status),
            despacho.getEntregadorId(),
            nome,
            posicao != null ? posicao.latitude() : null,
            posicao != null ? posicao.longitude() : null,
            posicao != null ? posicao.registradoEm() : null,
            total,
            restante,
            progresso,
            minutosAte(restante)
        );
    }

    /** Status da entrega traduzido para os status de pedido usados pelo front. */
    static String statusDoPedido(StatusDespacho status) {
        return switch (status) {
            case PENDENTE, ALOCADO -> "em_preparo";
            case COLETADO, EM_ROTA -> "saiu_para_entrega";
            case ENTREGUE -> "entregue";
            case CANCELADO -> "cancelado";
        };
    }

    private int minutosAte(int metros) {
        if (metros <= 0) {
            return 0;
        }
        double kmh = velocidadeMediaKmh > 0 ? velocidadeMediaKmh : 25.0;
        double metrosPorMinuto = kmh * 1000.0 / 60.0;
        return (int) Math.ceil(metros / metrosPorMinuto);
    }

    private int calcularValorFreteCentavos(Integer distanciaMetros) {
        double distanciaKm = distanciaMetros / 1000.0;
        return (int) Math.round(freteBaseCentavos + (distanciaKm * fretePorKmCentavos));
    }

    /**
     * Coordenadas de um ponto (origem = loja, destino = cliente): usa as coordenadas se vierem,
     * senão converte o endereço em texto. 400 se não vier nenhum dos dois; 422 se o endereço
     * não for localizado (o cliente deve corrigir o endereço).
     */
    /**
     * Origem (loja): coordenadas, endereço em texto ou, como combinado com Pedidos, o restauranteId,
     * buscando no Catálogo (Eq. 2) onde fica a loja. 422 se o Catálogo não conhecer o restaurante
     * ou não tiver o endereço dele; 503 se o Catálogo não responder.
     */
    private CoordenadasDTO resolverOrigem(Double latitude, Double longitude, String endereco, String restauranteId) {
        boolean temCoordenadas = latitude != null && longitude != null;
        boolean temEndereco = endereco != null && !endereco.isBlank();
        if (temCoordenadas || temEndereco || restauranteId == null || restauranteId.isBlank()) {
            return resolverPonto(latitude, longitude, endereco, "origem");
        }

        LocalRestaurante local = catalogoClient.buscarLocal(restauranteId.trim())
            .orElseThrow(() -> new BusinessException(
                "Restaurante não encontrado no Catálogo", HttpStatus.UNPROCESSABLE_ENTITY));
        if (local.temCoordenadas()) {
            return new CoordenadasDTO(local.latitude(), local.longitude());
        }
        if (local.temEndereco()) {
            return resolverPonto(null, null, local.endereco(), "origem");
        }
        throw new BusinessException("O Catálogo não informou o endereço do restaurante", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    private CoordenadasDTO resolverPonto(Double latitude, Double longitude, String endereco, String ponto) {
        if (latitude != null && longitude != null) {
            return new CoordenadasDTO(latitude, longitude);
        }
        if (endereco == null || endereco.isBlank()) {
            throw new BusinessException("Informe as coordenadas ou o endereço de " + ponto, HttpStatus.BAD_REQUEST);
        }
        return geocodingClient.buscar(endereco)
            .orElseThrow(() -> new BusinessException(
                "Não foi possível localizar o endereço de " + ponto, HttpStatus.UNPROCESSABLE_ENTITY));
    }
}
