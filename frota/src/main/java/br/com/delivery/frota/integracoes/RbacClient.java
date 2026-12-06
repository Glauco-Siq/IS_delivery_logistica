package br.com.delivery.frota.integracoes;

import br.com.delivery.frota.config.CorrelationIdFilter;
import br.com.delivery.frota.exceptions.AcessoNegadoException;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import br.com.delivery.frota.exceptions.TokenInvalidoException;
import br.com.delivery.frota.seguranca.UsuarioAutenticado;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Valida o token do usuário online no RBAC (Identidade): {@code POST /v1/tokens/validar}
 * com o token original no header Authorization. Falha fechada: se o RBAC não responder,
 * a requisição é recusada com 503 (nunca aceita sem validar).
 */
@Slf4j
@Component
public class RbacClient {

    private static final String TOKEN_INVALIDO = "Token invalido, expirado ou revogado";

    private final RestClient rbac;

    @Autowired
    public RbacClient(@Value("${identidade.rbac.url}") String rbacUrl,
                      @Value("${identidade.timeout.conexao:5s}") Duration timeoutConexao,
                      @Value("${identidade.timeout.leitura:30s}") Duration timeoutLeitura) {
        this(ClienteHttp.comTimeouts(timeoutConexao, timeoutLeitura), rbacUrl);
    }

    RbacClient(RestClient.Builder builder, String rbacUrl) {
        this.rbac = builder.baseUrl(rbacUrl).build();
    }

    /**
     * @param authorization valor completo do header ({@code Bearer <token>})
     * @return conta, papel e permissões atuais do usuário
     * @throws TokenInvalidoException token inválido, expirado, revogado ou com papel desatualizado (401)
     * @throws AcessoNegadoException o RBAC negou o acesso (403)
     * @throws ServicoIndisponivelException RBAC/Auth fora do ar ou sem resposta (503)
     */
    public UsuarioAutenticado validar(String authorization) {
        log.info("Frota validando token de usuario no RBAC (Identidade)");
        TokenValidado validado;
        try {
            validado = rbac.post()
                .uri("/v1/tokens/validar")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .header(CorrelationIdFilter.HEADER, ClienteHttp.correlationId())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(TokenValidado.class);
        } catch (HttpClientErrorException.Unauthorized invalido) {
            log.info("Frota: RBAC recusou o token (401)");
            throw new TokenInvalidoException(TOKEN_INVALIDO);
        } catch (HttpClientErrorException.Forbidden semPermissao) {
            log.info("Frota: RBAC negou o acesso (403)");
            throw new AcessoNegadoException("Acesso negado pelo RBAC");
        } catch (RestClientResponseException erro) {
            log.error("Frota: RBAC respondeu {} na validacao do token", erro.getStatusCode().value());
            throw indisponivel(erro);
        } catch (RestClientException semResposta) {
            log.error("Frota: RBAC nao respondeu: {}", semResposta.getMessage());
            throw indisponivel(semResposta);
        }

        if (validado == null || !Boolean.TRUE.equals(validado.ativo())
            || validado.contaId() == null || validado.role() == null) {
            throw new TokenInvalidoException(TOKEN_INVALIDO);
        }
        List<String> permissoes = validado.permissoes() == null ? List.of() : List.copyOf(validado.permissoes());
        return new UsuarioAutenticado(validado.contaId(), validado.role(), permissoes);
    }

    private static ServicoIndisponivelException indisponivel(Exception causa) {
        ServicoIndisponivelException ex = new ServicoIndisponivelException(
            "Servico de autorizacao (RBAC) indisponivel. Tente novamente em instantes.");
        ex.initCause(causa);
        return ex;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenValidado(Boolean ativo,
                         @JsonProperty("conta_id") UUID contaId,
                         String role,
                         String jti,
                         List<String> permissoes) {
    }
}
