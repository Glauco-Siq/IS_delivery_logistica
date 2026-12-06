package br.com.delivery.despacho.services;

import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.StatusDespacho;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.DTOs.RastreioResponseDTO;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;

import java.util.UUID;
@Service
public interface DespachoService {
    FreteResponseDTO calcularFrete(@Valid FreteRequestDTO dto);

    DespachoResponseDTO alocarDespacho(@Valid DespachoRequestDTO dto);

    DespachoResponseDTO consultarDespacho(UUID id);

    DespachoResponseDTO consultarPorPedidoId(String pedidoId);

    /** Entrega em andamento (alocado, coletado ou em rota) do entregador, para a tela dele no front. */
    DespachoResponseDTO consultarEntregaAtual(UUID entregadorId);

    DespachoResponseDTO cancelarDespacho(UUID id);

    /** Avança o status (coletado, em_rota, entregue). Ao concluir, libera o entregador e avisa Notificações. */
    DespachoResponseDTO atualizarStatus(UUID id, StatusDespacho novoStatus);

    /** Resumo da entrega para o front: entregador, posição, progresso e tempo estimado. */
    RastreioResponseDTO rastrearPorPedido(String pedidoId, String authorization);
}
