package br.com.delivery.frota.controllers;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.AlteracaoStatusRequest;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.exceptions.ApiErrorResponse;
import br.com.delivery.frota.seguranca.ControleAcesso;
import br.com.delivery.frota.services.interfaces.EntregadorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/entregadores")
@Tag(name = "Entregadores", description = "Gestao da frota de entregadores (Equipe 4 - Logistica)")
@SecurityRequirement(name = "bearer")
@ApiResponse(responseCode = "401", description = "Token ausente, invalido, expirado ou revogado (validado no RBAC)",
    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
@ApiResponse(responseCode = "403", description = "O papel do usuario nao permite a operacao",
    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
@ApiResponse(responseCode = "503", description = "RBAC ou Perfis (Identidade) indisponivel",
    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
@ApiResponse(responseCode = "500", description = "Erro interno",
    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
public class EntregadorController {
    private final EntregadorService entregadorService;
    private final ControleAcesso controleAcesso;

    @PostMapping
    @Operation(summary = "Cadastro manual de entregador (ADMIN)",
        description = "Normalmente nao e necessario: na primeira consulta ou alteracao de status de um id desconhecido, "
            + "a Frota importa o entregador da Identidade. Se usado, envie no campo 'id' o mesmo UUID do perfil na "
            + "Identidade. O entregador nasce 'disponivel'. nome, telefone e veiculo sao obrigatorios; placa e cpf sao opcionais.")
    @ApiResponse(responseCode = "201", description = "Entregador registrado (header Location aponta para ele)")
    @ApiResponse(responseCode = "400", description = "Campo obrigatorio ausente, id que nao e UUID ou JSON invalido",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Id, telefone ou cpf ja registrados",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<EntregadorResponse> cadastrarEntregador(@Valid @RequestBody EntregadorRequestDto entregadorRequestDto) {
        controleAcesso.exigirAdmin();
        EntregadorResponse criado = entregadorService.cadastrarEntregador(entregadorRequestDto);
        return ResponseEntity.created(URI.create("/api/v1/entregadores/" + criado.id())).body(criado);
    }

    @GetMapping
    @Operation(summary = "Lista entregadores (ADMIN e Despacho)",
        description = "Sem filtro lista todos. Usado pelo Despacho com ?status=disponivel.")
    @ApiResponse(responseCode = "200", description = "Lista de entregadores")
    @ApiResponse(responseCode = "400", description = "Status invalido",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<List<EntregadorResponse>> listarEntregadores(
        @Parameter(description = "Filtro opcional (aceita maiusculas)",
            schema = @Schema(type = "string", allowableValues = {"disponivel", "ocupado", "inativo"}))
        @RequestParam(required = false) StatusEntregador status) {
        controleAcesso.exigirAdmin();
        return ResponseEntity.ok(entregadorService.listarEntregadoresPorStatus(status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta entregador pelo id (ADMIN ou o proprio entregador)",
        description = "Se o id ainda nao esta na Frota, busca os dados na Identidade (M2M) e registra o entregador "
            + "como 'inativo'.")
    @ApiResponse(responseCode = "200", description = "Entregador encontrado")
    @ApiResponse(responseCode = "400", description = "Id invalido",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Entregador nao encontrado",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<EntregadorResponse> consultarEntregadorPorId(@PathVariable UUID id) {
        controleAcesso.exigirAdminOuProprioEntregador(id);
        return ResponseEntity.ok(entregadorService.consultarEntregador(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza dados cadastrais (ADMIN)",
        description = "nome, telefone e veiculo sao obrigatorios; placa e opcional (se omitida, e apagada).")
    @ApiResponse(responseCode = "200", description = "Entregador atualizado")
    @ApiResponse(responseCode = "400", description = "Campo obrigatorio ausente ou JSON invalido",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Entregador nao encontrado",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Telefone ja usado por outro entregador",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<EntregadorResponse> atualizarDados(@PathVariable UUID id,
                                                             @Valid @RequestBody EntregadorAtualizacaoDto entregadorAtualizacaoDto) {
        controleAcesso.exigirAdmin();
        return ResponseEntity.ok(entregadorService.atualizarDadosEntregador(id, entregadorAtualizacaoDto));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Altera o status do entregador",
        description = "Usado pelo Despacho para ocupar (alocar) e liberar entregadores, e pelo proprio entregador "
            + "(token ENTREGADOR) para ficar 'disponivel' ou 'inativo'. Se o id ainda nao esta na Frota, "
            + "ele e importado da Identidade antes. "
            + "Corpo: {\"status\": \"ocupado\"} ou apenas \"ocupado\". "
            + "Devolve 409 se o entregador ja estiver ocupado, se estiver inativo e for ocupado, "
            + "ou se estiver ocupado e for inativado.")
    @ApiResponse(responseCode = "200", description = "Status alterado")
    @ApiResponse(responseCode = "400", description = "Status invalido",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Entregador nao encontrado",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Transicao de status nao permitida",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<EntregadorResponse> alterarStatus(@PathVariable UUID id,
                                                            @Valid @RequestBody AlteracaoStatusRequest corpo) {
        controleAcesso.verificarAlteracaoDeStatus(id, corpo.status());
        return ResponseEntity.ok(entregadorService.alterarStatusEntregador(id, corpo.status()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Inativa o entregador (ADMIN)",
        description = "Exclusao logica: o entregador passa a 'inativo' e o historico de despachos e preservado.")
    @ApiResponse(responseCode = "204", description = "Entregador inativado")
    @ApiResponse(responseCode = "404", description = "Entregador nao encontrado",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Entregador esta em entrega",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    public ResponseEntity<Void> removerEntregador(@PathVariable UUID id) {
        controleAcesso.exigirAdmin();
        entregadorService.removerEntregador(id);
        return ResponseEntity.noContent().build();
    }
}
