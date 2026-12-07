package br.com.delivery.despacho.clients;

import br.com.delivery.despacho.entities.DTOs.CoordenadasDTO;
import br.com.delivery.despacho.entities.DTOs.NominatimResultadoDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Converte endereço em texto (da loja ou do cliente) em coordenadas, pelo Nominatim
 * (OpenStreetMap).
 *
 * <p>Só o texto do endereço sai do Despacho: nem nome, nem id do cliente, nem pedido. O endereço
 * e as coordenadas achadas não vão para o log.
 */
@Component
public class GeocodingClient {

    private static final Logger log = LoggerFactory.getLogger(GeocodingClient.class);

    /** Endereços guardados em memória: o cálculo do frete e o despacho do mesmo pedido buscam uma vez só. */
    static final int TAMANHO_CACHE = 500;

    private final RestClient restClient;
    private final String paises;
    private final Map<String, CoordenadasDTO> cache = Collections.synchronizedMap(
        new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CoordenadasDTO> maisAntigo) {
                return size() > TAMANHO_CACHE;
            }
        });
    private long ultimaChamada = 0;
    /** Política do Nominatim: no máximo 1 requisição por segundo. */
    private long intervaloMinimoMs = 1000;

    @Autowired
    public GeocodingClient(@Value("${geocoding.url}") String url,
                           @Value("${geocoding.user-agent}") String userAgent,
                           @Value("${geocoding.paises:br}") String paises) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(3));
        fabrica.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
            .baseUrl(url)
            .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
            .requestFactory(fabrica)
            .build();
        this.paises = paises == null ? "" : paises.trim();
    }

    public GeocodingClient(String url, String userAgent) {
        this(url, userAgent, "br");
    }

    /**
     * Retorna as coordenadas do endereço (o da loja e, quando Pedidos não manda coordenadas, o do
     * cliente), ou vazio se não achar ou se o Nominatim estiver fora do ar. A busca fica restrita
     * aos países de {@code geocoding.paises} (padrão: Brasil).
     * O endereço do cliente é dado pessoal: vai ao Nominatim só o necessário (rua, número, bairro,
     * cidade e UF, sem complemento), ele não vai para o log e no banco ficam só as coordenadas.
     */
    public Optional<CoordenadasDTO> buscar(String endereco) {
        String texto = endereco.trim().replaceAll("\\s+", " ");
        String chave = texto.toLowerCase(Locale.ROOT);

        CoordenadasDTO emCache = cache.get(chave);
        if (emCache != null) {
            log.info("[despacho] geocoding cache: endereco ja conhecido");
            return Optional.of(emCache);
        }

        try {
            esperarVez();
            log.info("[despacho] -> nominatim GET /search");

            NominatimResultadoDTO[] resultados = restClient.get()
                .uri(u -> {
                    u.path("/search")
                        .queryParam("q", texto)
                        .queryParam("format", "json")
                        .queryParam("limit", 1);
                    if (!paises.isEmpty()) {
                        u.queryParam("countrycodes", paises);
                    }
                    return u.build();
                })
                .retrieve()
                .body(NominatimResultadoDTO[].class);

            if (resultados == null || resultados.length == 0) {
                log.warn("[despacho] <- nominatim 200 sem resultado");
                return Optional.empty();
            }

            var coordenadas = new CoordenadasDTO(
                Double.parseDouble(resultados[0].lat()),
                Double.parseDouble(resultados[0].lon()));

            cache.put(chave, coordenadas);
            log.info("[despacho] <- nominatim 200 endereco encontrado");
            return Optional.of(coordenadas);

        } catch (RestClientException | NumberFormatException e) {
            log.warn("[despacho] xx nominatim sem resposta valida: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private synchronized void esperarVez() {
        long espera = intervaloMinimoMs - (System.currentTimeMillis() - ultimaChamada);
        if (espera > 0) {
            try {
                Thread.sleep(espera);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        ultimaChamada = System.currentTimeMillis();
    }
}
