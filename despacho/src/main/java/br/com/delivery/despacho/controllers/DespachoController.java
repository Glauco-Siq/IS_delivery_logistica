package br.com.delivery.despacho.controllers;

import static br.com.delivery.despacho.config.OpenApiConfig.TAG_ACOMPANHAMENTO;
import static br.com.delivery.despacho.config.OpenApiConfig.TAG_LOGISTICA;
import static br.com.delivery.despacho.config.OpenApiConfig.TAG_PEDIDOS;

import br.com.delivery.despacho.entities.DTOs.AtualizacaoStatusDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoRequestDTO;
import br.com.delivery.despacho.entities.DTOs.DespachoResponseDTO;
import br.com.delivery.despacho.entities.DTOs.FreteRequestDTO;
import br.com.delivery.despacho.entities.DTOs.FreteResponseDTO;
import br.com.delivery.despacho.entities.DTOs.RastreioResponseDTO;
import br.com.delivery.despacho.exceptions.ErrorResponseDTO;
import br.com.delivery.despacho.services.DespachoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    private static final String JSON = "application/json";

    private final DespachoService despachoService;

    @PostMapping("/fretes/calcular")
    @Tag(name = TAG_PEDIDOS)
    @Operation(
        summary = "Calcula o frete (checkout)",
        description = """
            Distância em linha reta entre a loja e o cliente e o valor do frete
            (R$ 5,00 + R$ 1,50 por km, em centavos). Não grava nada e não ocupa entregador.

            **Loja (origem)**: basta o `restauranteId`; o Despacho busca o endereço no Catálogo
            (Equipe 2). Também aceita `enderecoOrigem` ou coordenadas, e aí o Catálogo não é consultado.

            **Cliente (destino)**: `enderecoDestino` em texto (rua, número, bairro, cidade e UF, sem
            complemento) ou `latitudeDestino`/`longitudeDestino`. Se vierem os dois, valem as coordenadas.
            Só endereços no Brasil.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = JSON,
        schema = @Schema(implementation = FreteRequestDTO.class),
        examples = {
            @ExampleObject(name = "Loja pelo Catálogo", summary = "restauranteId + endereço do cliente (o combinado)",
                value = """
                    {"restauranteId": "7", "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"}"""),
            @ExampleObject(name = "Endereços em texto", summary = "Loja e cliente por endereço",
                value = """
                    {"enderecoOrigem": "Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE",
                     "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"}"""),
            @ExampleObject(name = "Coordenadas", summary = "Loja e cliente por coordenadas",
                value = """
                    {"latitudeOrigem": -8.8828, "longitudeOrigem": -36.4969,
                     "latitudeDestino": -8.8950, "longitudeDestino": -36.4880}""")
        }))
    @ApiResponse(responseCode = "200", description = "Frete calculado",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = FreteResponseDTO.class),
            examples = @ExampleObject(value = """
                {"distanciaMetros": 1672, "freteCentavos": 751}""")))
    @ApiResponse(responseCode = "400", description = "Faltou a loja ou o cliente (nem coordenadas, nem endereço, nem restauranteId)",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Informe as coordenadas ou o endereço de destino"}""")))
    @ApiResponse(responseCode = "422", description = "Endereço não localizado, restaurante não encontrado no Catálogo ou sem endereço lá",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Não foi possível localizar o endereço de destino"}""")))
    @ApiResponse(responseCode = "503", description = "O Catálogo não respondeu; tente de novo",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Um serviço do qual o despacho depende não respondeu. Tente novamente."}""")))
    public ResponseEntity<FreteResponseDTO> calcularFrete(@Valid @RequestBody FreteRequestDTO dto) {
        return ResponseEntity.ok(despachoService.calcularFrete(dto));
    }

    @PostMapping("/despachos")
    @Tag(name = TAG_PEDIDOS)
    @Operation(
        summary = "Cria o despacho e aloca um entregador (pedido aprovado)",
        description = """
            Chamado por Pedidos quando o pedido é aprovado. Escolhe um entregador disponível na
            Frota, marca ele como ocupado e abre o rastreio da entrega. Devolve o `id` do despacho,
            que é o que se usa para cancelar.

            **Idempotente pelo `pedidoId`**: mandar de novo o mesmo `pedidoId` devolve o despacho que
            já existe (também 201), sem alocar outro entregador. Dá para repetir a chamada com
            segurança se ela cair por tempo.

            Loja e cliente seguem as mesmas regras do cálculo de frete. Mande o `clienteId` (o `sub`
            do token do cliente) para o cliente ser avisado quando a entrega for concluída.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = JSON,
        schema = @Schema(implementation = DespachoRequestDTO.class),
        examples = {
            @ExampleObject(name = "Loja pelo Catálogo", summary = "restauranteId + endereço do cliente (o combinado)",
                value = """
                    {"pedidoId": "PED-123", "clienteId": "<sub do token do cliente>", "restauranteId": "7",
                     "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"}"""),
            @ExampleObject(name = "Endereços em texto", summary = "Loja e cliente por endereço",
                value = """
                    {"pedidoId": "PED-123", "clienteId": "<sub do token do cliente>",
                     "enderecoOrigem": "Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE",
                     "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"}"""),
            @ExampleObject(name = "Snake case", summary = "Os mesmos campos em snake_case",
                value = """
                    {"pedido_id": "PED-123", "cliente_id": "<sub do token do cliente>", "restaurante_id": "7",
                     "endereco_destino": "Rua Dom José, 100, Centro, Garanhuns, PE"}""")
        }))
    @ApiResponse(responseCode = "201", description = "Despacho criado e entregador alocado (status `alocado`), ou o despacho que já existia para este pedidoId",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = DespachoResponseDTO.class)))
    @ApiResponse(responseCode = "400", description = "Faltou o pedidoId, a loja ou o cliente, ou o JSON é inválido",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Informe as coordenadas ou o endereço de destino"}""")))
    @ApiResponse(responseCode = "422", description = "Endereço não localizado, problema com o restaurante no Catálogo ou nenhum entregador disponível",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Nenhum entregador disponível no momento"}""")))
    @ApiResponse(responseCode = "503", description = "A Frota ou o Catálogo não responderam; nada foi gravado, tente de novo",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Um serviço do qual o despacho depende não respondeu. Tente novamente."}""")))
    public ResponseEntity<DespachoResponseDTO> alocarDespacho(@Valid @RequestBody DespachoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(despachoService.alocarDespacho(dto));
    }

    @GetMapping("/despachos/{id}")
    @Tag(name = TAG_LOGISTICA)
    @Operation(summary = "Consulta um despacho pelo id")
    @ApiResponse(responseCode = "200", description = "Despacho encontrado")
    @ApiResponse(responseCode = "404", description = "Despacho não existe",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Despacho não encontrado"}""")))
    public ResponseEntity<DespachoResponseDTO> consultarDespacho(
        @Parameter(description = "id do despacho (devolvido pelo POST /despachos)") @PathVariable UUID id) {
        return ResponseEntity.ok(despachoService.consultarDespacho(id));
    }

    @GetMapping("/despachos")
    @Tag(name = TAG_PEDIDOS)
    @Operation(summary = "Consulta o despacho de um pedido",
        description = "Útil para descobrir o `id` do despacho (para cancelar) ou conferir o status da entrega.")
    @ApiResponse(responseCode = "200", description = "Despacho do pedido")
    @ApiResponse(responseCode = "404", description = "Não há despacho para este pedido",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Despacho não encontrado para o pedido informado"}""")))
    public ResponseEntity<DespachoResponseDTO> consultarDespachoPorPedido(
        @Parameter(description = "id do pedido, o mesmo enviado no POST /despachos", example = "PED-123")
        @RequestParam("pedido_id") String pedidoId) {
        return ResponseEntity.ok(despachoService.consultarPorPedidoId(pedidoId));
    }

    /** Entrega em andamento do entregador (tela do entregador no front). 404 se ele estiver livre. */
    @GetMapping("/despachos/atual")
    @Tag(name = TAG_LOGISTICA)
    @Operation(summary = "Entrega em andamento do entregador (tela do entregador)")
    @ApiResponse(responseCode = "200", description = "Entrega em andamento")
    @ApiResponse(responseCode = "404", description = "O entregador não tem entrega em andamento",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Nenhuma entrega em andamento para este entregador"}""")))
    public ResponseEntity<DespachoResponseDTO> consultarEntregaAtual(
        @Parameter(description = "id do entregador (sub do token)") @RequestParam("entregador_id") UUID entregadorId) {
        return ResponseEntity.ok(despachoService.consultarEntregaAtual(entregadorId));
    }

    /**
     * Acompanhamento da entrega pelo id do pedido (usado pelo front).
     * O header Authorization, se vier, é repassado só para o Tracking (última posição, que exige
     * token de CLIENTE, LOJA ou ADMIN). A Frota é chamada sem ele.
     */
    @GetMapping("/despachos/rastreio")
    @Tag(name = TAG_ACOMPANHAMENTO)
    @Operation(
        summary = "Acompanhamento do pedido (tela do cliente)",
        description = """
            Resumo pronto para a tela: status do pedido (`em_preparo`, `saiu_para_entrega`,
            `entregue`, `cancelado`), nome do entregador, progresso (0 a 1), distância que falta e
            previsão em minutos. Consulte de tempos em tempos (a cada 10 a 15 s, por exemplo).

            O header `Authorization: Bearer <token do cliente>` é opcional. Com ele, a resposta traz
            também a última posição do entregador (`latitudeAtual`/`longitudeAtual`); sem ele, esses
            campos vêm nulos e o resto vem normalmente.""")
    @ApiResponse(responseCode = "200", description = "Situação da entrega",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = RastreioResponseDTO.class),
            examples = @ExampleObject(value = """
                {"despachoId": "9a69af3a-8928-4acb-82a4-1eec05ad14ee", "pedidoId": "PED-123",
                 "status": "em_rota", "statusPedido": "saiu_para_entrega",
                 "entregadorId": "ebff99b9-6cdc-45f9-a609-d192eb1ab8df", "entregadorNome": "Carlos",
                 "latitudeAtual": -8.8901, "longitudeAtual": -36.4915,
                 "posicaoRegistradaEm": "2026-12-07T19:05:48Z",
                 "distanciaTotalMetros": 1672, "distanciaRestanteMetros": 627,
                 "progresso": 0.63, "etaMin": 2}""")))
    @ApiResponse(responseCode = "404", description = "Não há despacho para este pedido (ainda não foi aprovado)",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Despacho não encontrado para o pedido informado"}""")))
    public ResponseEntity<RastreioResponseDTO> rastrear(
        @Parameter(description = "id do pedido", example = "PED-123") @RequestParam("pedido_id") String pedidoId,
        @Parameter(description = "Opcional: `Bearer <token do cliente>`, para receber a última posição do entregador")
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return ResponseEntity.ok(despachoService.rastrearPorPedido(pedidoId, authorization));
    }

    @PatchMapping("/despachos/{id}/status")
    @Tag(name = TAG_LOGISTICA)
    @Operation(summary = "Avança o status da entrega (entregador)",
        description = """
            Corpo: `{"status": "coletado"}`, `"em_rota"` ou `"entregue"`. O status só anda para frente
            (`alocado` → `coletado` → `em_rota` → `entregue`); voltar dá 409. Ao entregar, o entregador
            volta a ficar disponível na Frota.""")
    @ApiResponse(responseCode = "200", description = "Status atualizado")
    @ApiResponse(responseCode = "404", description = "Despacho não existe",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Despacho não encontrado"}""")))
    @ApiResponse(responseCode = "409", description = "Status voltando ou despacho já entregue/cancelado",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Transição inválida: em_rota -> coletado"}""")))
    @ApiResponse(responseCode = "422", description = "Status que não se define por aqui (para cancelar, use /cancelar)",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Status permitidos: coletado, em_rota, entregue. Para cancelar, use PATCH /despachos/{id}/cancelar"}""")))
    public ResponseEntity<DespachoResponseDTO> atualizarStatus(@PathVariable UUID id,
                                                               @Valid @RequestBody AtualizacaoStatusDTO dto) {
        return ResponseEntity.ok(despachoService.atualizarStatus(id, dto.status()));
    }

    @PatchMapping("/despachos/{id}/cancelar")
    @Tag(name = TAG_PEDIDOS)
    @Operation(summary = "Cancela o despacho (pedido cancelado)",
        description = "Libera o entregador na Frota. Só antes da entrega ser concluída.")
    @ApiResponse(responseCode = "200", description = "Despacho cancelado (status `cancelado`)")
    @ApiResponse(responseCode = "404", description = "Despacho não existe",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Despacho não encontrado"}""")))
    @ApiResponse(responseCode = "409", description = "Despacho já entregue ou já cancelado",
        content = @Content(mediaType = JSON, schema = @Schema(implementation = ErrorResponseDTO.class),
            examples = @ExampleObject(value = """
                {"erro": true, "mensagem": "Não é possível cancelar um despacho já concluído ou cancelado"}""")))
    public ResponseEntity<DespachoResponseDTO> cancelarDespacho(
        @Parameter(description = "id do despacho (devolvido pelo POST /despachos)") @PathVariable UUID id) {
        return ResponseEntity.ok(despachoService.cancelarDespacho(id));
    }
}
