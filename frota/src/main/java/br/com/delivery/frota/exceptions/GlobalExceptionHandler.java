package br.com.delivery.frota.exceptions;

import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    // 400 - JSON malformado ou tipo/formato inválido
    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        CampoNaoInformadoException.class
    })
    public ResponseEntity<ApiErrorResponse> handleBadRequest(Exception ex) {
        if (ex instanceof CampoNaoInformadoException campoEx) {
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of(campoEx.getMessage()));
        }
        // Status inexistente (no corpo ou no ?status=): devolve a lista de valores aceitos
        if (NestedExceptionUtils.getMostSpecificCause(ex) instanceof StatusInvalidoException statusEx) {
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of(statusEx.getMessage()));
        }
        if (ex instanceof MethodArgumentTypeMismatchException tipoEx) {
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of("Parametro '" + tipoEx.getName() + "' invalido"));
        }
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiErrorResponse.of("Requisicao invalida ou JSON malformado"));
    }

    // 400 - Validação de campos (@Valid)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String mensagem = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .findFirst()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .orElse("Campo invalido");

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiErrorResponse.of(mensagem));
    }

    // 401 - Token inválido, expirado ou revogado
    @ExceptionHandler(TokenInvalidoException.class)
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(TokenInvalidoException ex) {
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 403 - Token válido, mas o papel não permite a operação (RBAC)
    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<ApiErrorResponse> handleForbidden(AcessoNegadoException ex) {
        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 404 - Recurso inexistente
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(RecursoNaoEncontradoException ex) {
        return ResponseEntity
            .status(HttpStatus.NOT_FOUND)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 404 - Rota inexistente (sem isto caía no handler genérico e virava 500)
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoRoute(NoResourceFoundException ex) {
        return ResponseEntity
            .status(HttpStatus.NOT_FOUND)
            .body(ApiErrorResponse.of("Rota nao encontrada: /" + ex.getResourcePath()));
    }

    // 405 - Método HTTP não suportado na rota
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity
            .status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(ApiErrorResponse.of("Metodo " + ex.getMethod() + " nao suportado nesta rota"));
    }

    // 415 - Content-Type não suportado
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity
            .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .body(ApiErrorResponse.of("Content-Type nao suportado. Use application/json"));
    }

    // 409 - Conflito de estado
    @ExceptionHandler(ConflitoEstadoException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(ConflitoEstadoException ex) {
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 409 - Duas requisições alteraram o mesmo entregador ao mesmo tempo (@Version)
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleConcurrency(OptimisticLockingFailureException ex) {
        log.warn("Frota: alteracao concorrente detectada: {}", ex.getMessage());
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiErrorResponse.of("O entregador foi alterado por outra requisicao. Tente novamente."));
    }

    // 409 - Restrição do banco (ex.: telefone duplicado)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Frota: violacao de integridade no banco: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiErrorResponse.of("Os dados informados conflitam com um entregador ja cadastrado"));
    }

    // 422 - Regra de negócio violada
    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(RegraNegocioException ex) {
        return ResponseEntity
            .status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 503 - Serviço de outra equipe fora do ar
    @ExceptionHandler(ServicoIndisponivelException.class)
    public ResponseEntity<ApiErrorResponse> handleServiceUnavailable(ServicoIndisponivelException ex) {
        return ResponseEntity
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(ApiErrorResponse.of(ex.getMessage()));
    }

    // 504 - Serviço de outra equipe não respondeu a tempo
    @ExceptionHandler({
        TempoEsgotadoServicoException.class,
        TimeoutException.class,
        SocketTimeoutException.class
    })
    public ResponseEntity<ApiErrorResponse> handleGatewayTimeout(Exception ex) {
        String msg = ex instanceof TempoEsgotadoServicoException
            ? ex.getMessage()
            : "Servico externo nao respondeu a tempo";

        return ResponseEntity
            .status(HttpStatus.GATEWAY_TIMEOUT)
            .body(ApiErrorResponse.of(msg));
    }

    // 500 - Erro interno (logado para não perder a causa)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex) {
        log.error("Frota: erro inesperado", ex);
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiErrorResponse.of("Erro interno no servidor"));
    }
}
