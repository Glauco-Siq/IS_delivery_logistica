package br.com.delivery.despacho.services;

import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;

import java.util.UUID;
@Service
public interface DespachoService {
    FreteResponseDTO calcularFrete(@Valid FreteRequestDTO dto);

    DespachoResponseDTO alocarDespacho(@Valid DespachoRequestDTO dto);

    DespachoResponseDTO consultarDespacho(UUID id);

    DespachoResponseDTO consultarPorPedidoId(String pedidoId);

    DespachoResponseDTO cancelarDespacho(UUID id);
}
