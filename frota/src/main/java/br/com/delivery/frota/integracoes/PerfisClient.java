package br.com.delivery.frota.integracoes;

import br.com.delivery.frota.config.CorrelationIdFilter;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Consulta os dados cadastrais do entregador no Perfis (Identidade) com o cliente M2M
 * próprio da Frota ({@code logistica_frota}, escopo {@code entregadores:ler_integracao}).
 *
 * <p>O token M2M é obtido no Auth por Client Credentials e reaproveitado até perto de expirar.
 * O segredo vem só de variável de ambiente e nem ele nem o token são escritos em log.
 * Sem segredo configurado a integração fica desligada e a Frota trabalha só com o próprio banco.
 */
@Slf4j
@Component
public class PerfisClient {

    /** Renova o token um pouco antes de expirar, para não usar um token vencendo no caminho. */
    static final Duration MARGEM_RENOVACAO = Duration.ofSeconds(30);

    private final RestClient auth;
    private final RestClient perfis;
    private final String clientId;
    private final String clientSecret;
    private final String resource;
    private final String scope;

    private String tokenAtual;
    private Instant tokenExpiraEm = Instant.MIN;

    @Autowired
    public PerfisClient(@Value("${identidade.auth.url}") String authUrl,
                        @Value("${identidade.perfis.url}") String perfisUrl,
                        @Value("${identidade.m2m.client-id}") String clientId,
                        @Value("${identidade.m2m.client-secret:}") String clientSecret,
                        @Value("${identidade.m2m.resource}") String resource,
                        @Value("${identidade.m2m.scope}") String scope,
                        @Value("${identidade.timeout.conexao:5s}") Duration timeoutConexao,
                        @Value("${identidade.timeout.leitura:30s}") Duration timeoutLeitura) {
        this(ClienteHttp.comTimeouts(timeoutConexao, timeoutLeitura),
            authUrl, perfisUrl, clientId, clientSecret, resource, scope);
    }

    PerfisClient(RestClient.Builder builder, String authUrl, String perfisUrl, String clientId,
                 String clientSecret, String resource, String scope) {
        this.auth = builder.clone().baseUrl(authUrl).build();
        this.perfis = builder.clone().baseUrl(perfisUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.resource = resource;
        this.scope = scope;
    }

    /** A integração só fica ativa com o segredo M2M configurado (IDENTIDADE_M2M_CLIENT_SECRET). */
    public boolean habilitado() {
        return clientSecret != null && !clientSecret.isBlank();
    }

    /**
     * Busca o entregador no Perfis.
     *
     * @return os dados do entregador, ou vazio se ele não existir na Identidade
     *     (ou se a integração estiver desligada)
     * @throws ServicoIndisponivelException se o Auth ou o Perfis estiverem fora do ar,
     *     não responderem a tempo ou recusarem a credencial da Frota
     */
    public Optional<DadosEntregadorIdentidade> buscarEntregador(UUID id) {
        if (!habilitado()) {
            log.debug("Frota: integracao M2M com o Perfis desligada (segredo nao configurado)");
            return Optional.empty();
        }
        log.info("Frota consultando API de Perfis (Identidade) para o entregador {}", id);
        return consultar(id, true);
    }

    private Optional<DadosEntregadorIdentidade> consultar(UUID id, boolean podeRenovarToken) {
        try {
            DadosEntregadorIdentidade dados = perfis.get()
                .uri("/v1/integracoes/logistica/entregadores/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token())
                .header(CorrelationIdFilter.HEADER, ClienteHttp.correlationId())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(DadosEntregadorIdentidade.class);
            log.info("Frota: Perfis devolveu os dados do entregador {}", id);
            return Optional.ofNullable(dados);
        } catch (HttpClientErrorException.NotFound naoExiste) {
            log.info("Frota: entregador {} nao existe no Perfis", id);
            return Optional.empty();
        } catch (HttpClientErrorException.Unauthorized tokenRecusado) {
            // token expirou ou foi revogado antes do previsto: pede outro uma única vez
            descartarToken();
            if (podeRenovarToken) {
                log.info("Frota: Perfis recusou o token M2M; obtendo um novo");
                return consultar(id, false);
            }
            throw indisponivel("Perfis recusou o token M2M da Frota (401)", tokenRecusado);
        } catch (RestClientResponseException erro) {
            throw indisponivel("Perfis respondeu " + erro.getStatusCode().value()
                + " na consulta do entregador", erro);
        } catch (RestClientException semResposta) {
            throw indisponivel("Perfis nao respondeu: " + semResposta.getMessage(), semResposta);
        }
    }

    /** Token M2M em cache; pede um novo ao Auth quando não há ou está perto de expirar. */
    private synchronized String token() {
        if (tokenAtual != null && Instant.now().isBefore(tokenExpiraEm)) {
            return tokenAtual;
        }
        log.info("Frota obtendo token M2M no Auth (Identidade) para o cliente {}", clientId);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("resource", resource);
        form.add("scope", scope);
        try {
            RespostaToken resposta = auth.post()
                .uri("/v1/oauth/tokens")
                .headers(h -> h.setBasicAuth(clientId, clientSecret))
                .header(CorrelationIdFilter.HEADER, ClienteHttp.correlationId())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(RespostaToken.class);
            if (resposta == null || resposta.accessToken() == null || resposta.accessToken().isBlank()) {
                throw new ServicoIndisponivelException(
                    "Servico de Perfis (Identidade) indisponivel: o Auth nao devolveu o token M2M.");
            }
            long validade = resposta.expiresIn() == null ? 0 : resposta.expiresIn();
            tokenAtual = resposta.accessToken();
            tokenExpiraEm = Instant.now().plusSeconds(validade).minus(MARGEM_RENOVACAO);
            return tokenAtual;
        } catch (RestClientResponseException erro) {
            throw indisponivel("Auth recusou a credencial M2M da Frota (HTTP "
                + erro.getStatusCode().value() + ")", erro);
        } catch (RestClientException semResposta) {
            throw indisponivel("Auth nao respondeu: " + semResposta.getMessage(), semResposta);
        }
    }

    private synchronized void descartarToken() {
        tokenAtual = null;
        tokenExpiraEm = Instant.MIN;
    }

    private static ServicoIndisponivelException indisponivel(String motivo, Exception causa) {
        log.error("Frota: falha na integracao com a Identidade: {}", motivo);
        ServicoIndisponivelException ex = new ServicoIndisponivelException(
            "Servico de Perfis (Identidade) indisponivel. Tente novamente em instantes.");
        ex.initCause(causa);
        return ex;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespostaToken(@JsonProperty("access_token") String accessToken,
                         @JsonProperty("expires_in") Long expiresIn) {
    }
}
