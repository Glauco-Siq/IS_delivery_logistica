package br.com.delivery.despacho.clients;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Busca no Catálogo (Equipe 2) onde fica o restaurante, para usar como origem da entrega.
 * Combinado com Pedidos (Eq. 3): o endereço da loja não vem no pedido, a Logística busca no Catálogo
 * pelo restauranteId.
 *
 * <p>Contrato do Catálogo (repositório CatalogosDelivery, serviço restaurantes-service):
 * {@code GET /api/restaurantes/{id}} é público (sem token), devolve 404 para restaurante inexistente
 * e traz o endereço em campos no topo: logradouro, numero, complemento, bairro, cidade, estado e cep.
 * Não há coordenadas, então o endereço vai para o geocoding (sem complemento e sem CEP).
 * Local: http://localhost:8004. Staging: https://catalogo-restaurantes.onrender.com.
 *
 * <p>URL e rota são configuráveis (CATALOGO_SERVICE_URL e CATALOGO_ROTA_RESTAURANTE), e a leitura
 * também aceita latitude/longitude ou um objeto endereco, caso o Catálogo passe a mandar.
 */
@Component
public class CatalogoClient {

    /** Onde fica o restaurante: coordenadas, ou endereço em texto para o geocoding. */
    public record LocalRestaurante(Double latitude, Double longitude, String endereco) {
        public boolean temCoordenadas() {
            return latitude != null && longitude != null;
        }

        public boolean temEndereco() {
            return endereco != null && !endereco.isBlank();
        }
    }

    private static final List<String> CHAVES_ANINHADAS = List.of("endereco", "localizacao", "coordenadas");

    private final RestClient restClient;
    private final String rotaRestaurante;

    @Autowired
    public CatalogoClient(@Value("${services.catalogo.url:http://localhost:8004}") String baseUrl,
                          @Value("${services.catalogo.rota-restaurante:/api/restaurantes/{id}}") String rotaRestaurante,
                          @Value("${services.http.timeout-conexao:3s}") Duration timeoutConexao,
                          @Value("${services.http.timeout-leitura:10s}") Duration timeoutLeitura) {
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(TimeoutsHttp.fabrica(timeoutConexao, timeoutLeitura))
            .requestInterceptor(new LogChamadasHttp("Catalogo"))
            .build();
        this.rotaRestaurante = rotaRestaurante;
    }

    /** Com os tempos limite padrão: 3 s para conectar e 10 s para responder. */
    public CatalogoClient(String baseUrl, String rotaRestaurante) {
        this(baseUrl, rotaRestaurante, TimeoutsHttp.CONEXAO, TimeoutsHttp.LEITURA);
    }

    /**
     * Local do restaurante. Vazio se o Catálogo não conhece o restaurante (404).
     * Se o Catálogo não responder, a exceção sobe e a API devolve 503.
     */
    public Optional<LocalRestaurante> buscarLocal(String restauranteId) {
        String cid = MDC.get("correlationId");
        Map<String, Object> restaurante;
        try {
            restaurante = restClient.get()
                .uri(rotaRestaurante, restauranteId)
                .header("X-Correlation-Id", cid != null ? cid : UUID.randomUUID().toString())
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (HttpClientErrorException.NotFound naoEncontrado) {
            return Optional.empty();
        }
        if (restaurante == null) {
            return Optional.empty();
        }
        return Optional.of(lerLocal(restaurante));
    }

    static LocalRestaurante lerLocal(Map<String, Object> restaurante) {
        Double latitude = numero(restaurante, "latitude", "lat");
        Double longitude = numero(restaurante, "longitude", "lng", "lon");
        String endereco = null;

        Object campoEndereco = restaurante.get("endereco");
        if (campoEndereco instanceof String texto && !texto.isBlank()) {
            endereco = texto.trim();
        }

        for (String chave : CHAVES_ANINHADAS) {
            if (restaurante.get(chave) instanceof Map<?, ?> aninhado) {
                Map<String, Object> mapa = comoMapa(aninhado);
                if (latitude == null || longitude == null) {
                    latitude = numero(mapa, "latitude", "lat");
                    longitude = numero(mapa, "longitude", "lng", "lon");
                }
                if (endereco == null && "endereco".equals(chave)) {
                    endereco = montarEndereco(mapa);
                }
            }
        }
        if (endereco == null) {
            endereco = montarEndereco(restaurante);
        }
        return new LocalRestaurante(latitude, longitude, endereco);
    }

    /** "Rua X, 10, Centro, Garanhuns, PE" a partir dos campos que existirem (sem complemento). */
    private static String montarEndereco(Map<String, Object> mapa) {
        List<String> partes = new ArrayList<>();
        adicionar(partes, texto(mapa, "logradouro", "rua"));
        if (partes.isEmpty()) {
            return null;
        }
        adicionar(partes, texto(mapa, "numero"));
        adicionar(partes, texto(mapa, "bairro"));
        adicionar(partes, texto(mapa, "cidade"));
        adicionar(partes, texto(mapa, "uf", "estado"));
        return String.join(", ", partes);
    }

    private static void adicionar(List<String> partes, String valor) {
        if (valor != null && !valor.isBlank()) {
            partes.add(valor.trim());
        }
    }

    private static String texto(Map<String, Object> mapa, String... chaves) {
        for (String chave : chaves) {
            Object valor = mapa.get(chave);
            if (valor instanceof String || valor instanceof Number) {
                return valor.toString();
            }
        }
        return null;
    }

    private static Double numero(Map<String, Object> mapa, String... chaves) {
        for (String chave : chaves) {
            Object valor = mapa.get(chave);
            if (valor instanceof Number n) {
                return n.doubleValue();
            }
            if (valor instanceof String s) {
                try {
                    return Double.valueOf(s.trim());
                } catch (NumberFormatException e) {
                    // não é número: tenta a próxima chave
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> comoMapa(Map<?, ?> mapa) {
        return (Map<String, Object>) mapa;
    }
}
