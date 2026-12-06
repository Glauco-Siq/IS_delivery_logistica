package br.com.delivery.tracking.controller;

import br.com.delivery.tracking.dto.RastreioRequest;
import br.com.delivery.tracking.entity.Rastreio;
import br.com.delivery.tracking.service.RastreioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/rastreios")
public class RastreioController {
    
    private final RastreioService service;

    public RastreioController(RastreioService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Rastreio registrar(@Valid @RequestBody RastreioRequest request) {
        return service.registrar(request);
    }
}
