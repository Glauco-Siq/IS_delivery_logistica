package br.com.delivery.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rota de saúde exigida pelo documento de requisitos (seção 5): {@code GET /saude}.
 * Mesmo formato da Frota e do Despacho: diz se o serviço e o banco estão no ar.
 */
@RestController
@Tag(name = "Saude")
public class SaudeController {

    private static final Logger log = LoggerFactory.getLogger(SaudeController.class);

    public record SaudeResponse(String servico, String status, String banco, Instant verificadoEm) {
    }

    private final JdbcTemplate jdbc;

    public SaudeController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/saude")
    @Operation(summary = "Verifica se o servico e o banco estao no ar")
    @ApiResponse(responseCode = "200", description = "Servico e banco no ar")
    @ApiResponse(responseCode = "503", description = "Banco de dados indisponivel")
    public ResponseEntity<SaudeResponse> saude() {
        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        try {
            jdbc.queryForObject("select 1", Integer.class);
            return ResponseEntity.ok(new SaudeResponse("tracking", "UP", "UP", agora));
        } catch (RuntimeException e) {
            log.warn("Tracking: banco de dados indisponivel na verificacao de saude: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new SaudeResponse("tracking", "DOWN", "DOWN", agora));
        }
    }
}
