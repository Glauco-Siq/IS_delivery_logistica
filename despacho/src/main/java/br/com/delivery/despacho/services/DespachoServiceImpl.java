package br.com.delivery.despacho.services;

import br.com.delivery.despacho.clients.FrotaClient;
import br.com.delivery.despacho.clients.FrotaClient.EntregadorFrotaDTO;
import br.com.delivery.despacho.clients.TrackingClient;
import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;
import br.com.delivery.despacho.exceptions.BusinessException;
import br.com.delivery.despacho.repositories.DespachoRepository;
import br.com.delivery.despacho.services.utils.Haversine;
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

    @Value("${frete.base-centavos}")
    private int freteBaseCentavos;

    @Value("${frete.por-km-centavos}")
    private int fretePorKmCentavos;

    public record ResultadoAlocacao(DespachoResponseDTO despacho, boolean criadoAgora) {}
    @Override
    public FreteResponseDTO calcularFrete(FreteRequestDTO dto) {
        Integer distanciaMetros = Haversine.calcularDistanciaMetros(dto.latitudeOrigem(), dto.longitudeOrigem(), dto.latitudeDestino(), dto.longitudeDestino());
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

        Integer distanciaMetros = Haversine.calcularDistanciaMetros(dto.latitudeOrigem(), dto.longitudeOrigem(), dto.latitudeDestino(), dto.longitudeDestino());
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
        despacho.setLatitudeOrigem(dto.latitudeOrigem());
        despacho.setLongitudeOrigem(dto.longitudeOrigem());
        despacho.setLatitudeDestino(dto.latitudeDestino());
        despacho.setLongitudeDestino(dto.longitudeDestino());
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

    private int calcularValorFreteCentavos(Integer distanciaMetros) {
        double distanciaKm = distanciaMetros / 1000.0;
        return (int) Math.round(freteBaseCentavos + (distanciaKm * fretePorKmCentavos));
    }
}
