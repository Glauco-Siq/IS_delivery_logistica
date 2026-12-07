package br.com.delivery.despacho.controllers;

import br.com.delivery.despacho.entities.DTOs.AtualizacaoStatusDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.DTOs.RastreioResponseDTO;
import br.com.delivery.despacho.services.DespachoService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DespachoController {

    private final DespachoService despachoService;

    @PostMapping("/fretes/calcular")
    public ResponseEntity<FreteResponseDTO> calcularFrete(@Valid @RequestBody FreteRequestDTO dto) {
        return ResponseEntity.ok(despachoService.calcularFrete(dto));
    }

    @PostMapping("/despachos")
    public ResponseEntity<DespachoResponseDTO> alocarDespacho(@Valid @RequestBody DespachoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(despachoService.alocarDespacho(dto));
    }

    @GetMapping("/despachos/{id}")
    public ResponseEntity<DespachoResponseDTO> consultarDespacho(@PathVariable UUID id) {
        return ResponseEntity.ok(despachoService.consultarDespacho(id));
    }

    @GetMapping("/despachos")
    public ResponseEntity<DespachoResponseDTO> consultarDespachoPorPedido(@RequestParam("pedido_id") String pedidoId) {
        return ResponseEntity.ok(despachoService.consultarPorPedidoId(pedidoId));
    }

    /** Entrega em andamento do entregador (tela do entregador no front). 404 se ele estiver livre. */
    @GetMapping("/despachos/atual")
    public ResponseEntity<DespachoResponseDTO> consultarEntregaAtual(@RequestParam("entregador_id") UUID entregadorId) {
        return ResponseEntity.ok(despachoService.consultarEntregaAtual(entregadorId));
    }

    /**
     * Acompanhamento da entrega pelo id do pedido (usado pelo front).
     * O header Authorization, se vier, é repassado só para o Tracking (última posição, que exige
     * token de CLIENTE, LOJA ou ADMIN). A Frota é chamada sem ele.
     */
    @GetMapping("/despachos/rastreio")
    public ResponseEntity<RastreioResponseDTO> rastrear(
        @RequestParam("pedido_id") String pedidoId,
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return ResponseEntity.ok(despachoService.rastrearPorPedido(pedidoId, authorization));
    }

    @PatchMapping("/despachos/{id}/status")
    public ResponseEntity<DespachoResponseDTO> atualizarStatus(@PathVariable UUID id,
                                                               @Valid @RequestBody AtualizacaoStatusDTO dto) {
        return ResponseEntity.ok(despachoService.atualizarStatus(id, dto.status()));
    }

    @PatchMapping("/despachos/{id}/cancelar")
    public ResponseEntity<DespachoResponseDTO> cancelarDespacho(@PathVariable UUID id) {
        return ResponseEntity.ok(despachoService.cancelarDespacho(id));
    }
}
