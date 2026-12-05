package br.com.delivery.frota.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/** Erros que não acontecem pelos endpoints atuais, mas fazem parte do padrão da equipe. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static void assertErro(ResponseEntity<ApiErrorResponse> resposta, HttpStatus status, String mensagem) {
        assertThat(resposta.getStatusCode()).isEqualTo(status);
        assertThat(resposta.getBody()).isNotNull();
        assertThat(resposta.getBody().erro()).isTrue();
        assertThat(resposta.getBody().mensagem()).isEqualTo(mensagem);
    }

    @Test
    void campoNaoInformadoVira400() {
        assertErro(handler.handleBadRequest(new CampoNaoInformadoException("nome obrigatorio")),
            HttpStatus.BAD_REQUEST, "nome obrigatorio");
    }

    @Test
    void regraDeNegocioVira422() {
        assertErro(handler.handleBusinessRule(new RegraNegocioException("regra")),
            HttpStatus.UNPROCESSABLE_ENTITY, "regra");
    }

    @Test
    void servicoIndisponivelVira503() {
        assertErro(handler.handleServiceUnavailable(new ServicoIndisponivelException("Identidade fora do ar")),
            HttpStatus.SERVICE_UNAVAILABLE, "Identidade fora do ar");
    }

    @Test
    void tempoEsgotadoVira504ComMensagemPropria() {
        assertErro(handler.handleGatewayTimeout(new TempoEsgotadoServicoException("Identidade demorou")),
            HttpStatus.GATEWAY_TIMEOUT, "Identidade demorou");
    }

    @Test
    void timeoutsGenericosViram504() {
        assertErro(handler.handleGatewayTimeout(new SocketTimeoutException("read timed out")),
            HttpStatus.GATEWAY_TIMEOUT, "Servico externo nao respondeu a tempo");
        assertErro(handler.handleGatewayTimeout(new TimeoutException()),
            HttpStatus.GATEWAY_TIMEOUT, "Servico externo nao respondeu a tempo");
    }

    @Test
    void concorrenciaVira409() {
        assertErro(handler.handleConcurrency(new ObjectOptimisticLockingFailureException("Entregador", "id")),
            HttpStatus.CONFLICT, "O entregador foi alterado por outra requisicao. Tente novamente.");
    }

    @Test
    void violacaoDeIntegridadeVira409() {
        assertErro(handler.handleDataIntegrity(new DataIntegrityViolationException("unique telefone")),
            HttpStatus.CONFLICT, "Os dados informados conflitam com um entregador ja cadastrado");
    }

    @Test
    void erroInesperadoVira500SemVazarDetalhes() {
        assertErro(handler.handleGeneric(new IllegalStateException("detalhe interno")),
            HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno no servidor");
    }
}
