package br.com.delivery.tracking.exception;

import br.com.delivery.tracking.service.LocalizacaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> naoEncontrado(RecursoNaoEncontradoException erro) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErroResponse.de(erro.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> dadosInvalidos(MethodArgumentNotValidException erro){
        var resultado = erro.getBindingResult();
        var lista = resultado.getFieldErrors();
        var primeiro = lista.get(0);
        String mensagem = primeiro.getDefaultMessage();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ErroResponse.de(mensagem));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> jsonInvalido(HttpMessageNotReadableException erro){
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ErroResponse.de("Json inválido, verifique a sintaxe"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> erroInesperado(Exception e){
        log.error("Erro inesperado no tracking", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ErroResponse.de("Ocorreu um erro inesperado"));
    }

    @ExceptionHandler(NaoAutenticadoException.class)
    public ResponseEntity<ErroResponse> naoAutenticado(NaoAutenticadoException erro) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ErroResponse.de(erro.getMessage()));
    }

    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<ErroResponse> acessoNegado(AcessoNegadoException erro) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ErroResponse.de(erro.getMessage()));
    }

    @ExceptionHandler(IdentidadeIndisponivelException.class)
    public ResponseEntity<ErroResponse> identidadeIndisponivel(IdentidadeIndisponivelException erro) {
        log.warn("Identidade indisponível: {}", erro.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ErroResponse.de(erro.getMessage()));
    }
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErroResponse> rotaNaoEncontrada(NoResourceFoundException erro) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ErroResponse.de("Rota não encontrada"));
    }



}
