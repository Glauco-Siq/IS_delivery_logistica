package br.com.delivery.tracking.service;

import br.com.delivery.tracking.dto.RastreioRequest;
import br.com.delivery.tracking.entity.Rastreio;
import br.com.delivery.tracking.repository.RastreioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class RastreioService {
    private static final Logger log = LoggerFactory.getLogger(RastreioService.class);

    private final RastreioRepository repository;

    public RastreioService(RastreioRepository repository) {
        this.repository = repository;
    }

    public Rastreio registrar(RastreioRequest request) {
        return repository.findById(request.despachoId())
            .map(existente -> {
                log.info("[tracking] <= rastreio ja registrado despacho={}", request.despachoId());
                return existente;
            })
            .orElseGet(() -> {
                Rastreio novo = new Rastreio();
                novo.setDespachoId(request.despachoId());
                novo.setPedidoId(request.pedidoId());
                novo.setEntregadorId(request.entregadorId());
                novo.setCriadoEm(Instant.now());

                log.info("[tracking] <= novo rastreio despacho={} entregador={}",
                    request.despachoId(), request.entregadorId());
                return repository.save(novo);
            });
    }
}
