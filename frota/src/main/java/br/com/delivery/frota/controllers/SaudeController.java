package br.com.delivery.frota.controllers;

import br.com.delivery.frota.repositories.EntregadorRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Rota de saúde exigida pelo documento de requisitos (seção 5): {@code GET /saude}. */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Saude")
public class SaudeController {

    public record SaudeResponse(String servico, String status, String banco, Instant verificadoEm) {
    }

    private final EntregadorRepository entregadorRepository;

    @GetMapping("/saude")
    @Operation(summary = "Verifica se o servico e o banco estao no ar")
    @ApiResponse(responseCode = "200", description = "Servico e banco no ar")
    @ApiResponse(responseCode = "503", description = "Banco de dados indisponivel")
    public ResponseEntity<SaudeResponse> saude() {
        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        try {
            entregadorRepository.count();
            return ResponseEntity.ok(new SaudeResponse("frota", "UP", "UP", agora));
        } catch (RuntimeException e) {
            log.warn("Frota: banco de dados indisponivel na verificacao de saude: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new SaudeResponse("frota", "DOWN", "DOWN", agora));
        }
    }
}
