package br.com.delivery.frota.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.delivery.frota.controllers.SaudeController.SaudeResponse;
import br.com.delivery.frota.repositories.EntregadorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class SaudeControllerTest {

    private final EntregadorRepository repository = mock(EntregadorRepository.class);
    private final SaudeController controller = new SaudeController(repository);

    @Test
    void upQuandoOBancoResponde() {
        when(repository.count()).thenReturn(3L);

        ResponseEntity<SaudeResponse> resposta = controller.saude();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody().status()).isEqualTo("UP");
        assertThat(resposta.getBody().servico()).isEqualTo("frota");
    }

    @Test
    void downCom503QuandoOBancoCai() {
        when(repository.count()).thenThrow(new DataAccessResourceFailureException("conexao recusada"));

        ResponseEntity<SaudeResponse> resposta = controller.saude();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(resposta.getBody().status()).isEqualTo("DOWN");
        assertThat(resposta.getBody().banco()).isEqualTo("DOWN");
    }
}
