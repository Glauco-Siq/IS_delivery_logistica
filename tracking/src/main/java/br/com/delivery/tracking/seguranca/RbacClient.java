package br.com.delivery.tracking.seguranca;

import br.com.delivery.tracking.exception.AcessoNegadoException;
import br.com.delivery.tracking.exception.IdentidadeIndisponivelException;
import br.com.delivery.tracking.exception.NaoAutenticadoException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Valida o token online no RBAC: POST /v1/tokens/validar, sem body.
 * Falha fechada: se o RBAC nao responder, recusa com 503 (nunca aceita sem validar).
 */
@Component
public class RbacClient {

    private static final Logger log = LoggerFactory.getLogger(RbacClient.class);
    private static final String TOKEN_INVALIDO = "Token invalido, expirado ou revogado";

    private final RestClient rbac;

    @Autowired
    public RbacClient(@Value("${identidade.rbac.url}") String rbacUrl,
                      @Value("${identidade.timeout.conexao:5s}") Duration conexao,
                      @Value("${identidade.timeout.leitura:40s}") Duration leitura) {
        this(RestClient.builder().requestFactory(fabrica(conexao, leitura)), rbacUrl);
    }

    // usado nos testes (MockRestServiceServer)
    RbacClient(RestClient.Builder builder, String rbacUrl) {
        this.rbac = builder.baseUrl(rbacUrl).build();
    }

    public UsuarioAutenticado validar(String authorization) {
        log.info("-> Tracking chamando RBAC: POST /v1/tokens/validar");
        TokenValidado validado;
        try {
            validado = rbac.post()
                    .uri("/v1/tokens/validar")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(TokenValidado.class);
        } catch (HttpClientErrorException.Unauthorized e) {
            log.info("<- RBAC respondeu 401 (token recusado)");
            throw new NaoAutenticadoException(TOKEN_INVALIDO);
        } catch (HttpClientErrorException.Forbidden e) {
            log.info("<- RBAC respondeu 403");
            throw new AcessoNegadoException("Acesso negado pelo RBAC");
        } catch (RestClientResponseException e) {
            log.error("<- RBAC respondeu {} inesperado", e.getStatusCode().value());
            throw indisponivel();
        } catch (RestClientException e) {
            log.error("xx RBAC sem resposta: {}", e.getMessage());
            throw indisponivel();
        }

        if (validado == null || !Boolean.TRUE.equals(validado.ativo())
                || validado.contaId() == null || validado.role() == null) {
            log.info("<- RBAC respondeu 200, mas token inativo");
            throw new NaoAutenticadoException(TOKEN_INVALIDO);
        }
        log.info("<- RBAC respondeu 200: conta={} role={}", validado.contaId(), validado.role());
        List<String> permissoes = validado.permissoes() == null ? List.of() : List.copyOf(validado.permissoes());
        return new UsuarioAutenticado(validado.contaId(), validado.role(), permissoes);
    }

    private static IdentidadeIndisponivelException indisponivel() {
        return new IdentidadeIndisponivelException(
                "Servico de autorizacao (RBAC) indisponivel. Tente novamente em instantes.");
    }

    private static JdkClientHttpRequestFactory fabrica(Duration conexao, Duration leitura) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(conexao).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(leitura);
        return fabrica;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenValidado(Boolean ativo,
                         @JsonProperty("conta_id") String contaId,
                         String role,
                         String jti,
                         List<String> permissoes) {
    }
}
