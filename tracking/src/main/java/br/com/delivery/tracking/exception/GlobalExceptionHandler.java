package br.com.delivery.tracking.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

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

}
