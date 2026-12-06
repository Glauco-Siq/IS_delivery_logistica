package br.com.delivery.despacho.clients;

import br.com.delivery.despacho.entities.DTOs.CoordenadasDTO;
import br.com.delivery.despacho.entities.DTOs.NominatimResultadoDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class GeocodingClient {

    private static final Logger log = LoggerFactory.getLogger(GeocodingClient.class);

    private final RestClient restClient;
    private final Map<String, CoordenadasDTO> cache = new ConcurrentHashMap<>();
    private long ultimaChamada = 0;

    public GeocodingClient(@Value("${geocoding.url}") String url,
                           @Value("${geocoding.user-agent}") String userAgent) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(3));
        fabrica.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
            .baseUrl(url)
            .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
            .requestFactory(fabrica)
            .build();
    }

    /**
     * Converte um endereço em coordenadas: o da loja (origem) e, quando Pedidos não manda
     * coordenadas, o do cliente (destino).
     * O endereço do cliente é dado pessoal: só o necessário vai ao Nominatim (rua, número,
     * bairro, cidade e UF, sem complemento) e no banco ficam só as coordenadas.
     * Retorna vazio se não achar ou se o Nominatim estiver fora do ar.
     */
    public Optional<CoordenadasDTO> buscar(String endereco) {
        String chave = endereco.trim().toLowerCase();

        CoordenadasDTO emCache = cache.get(chave);
        if (emCache != null) {
            log.info("[despacho] geocoding cache: endereco ja conhecido");
            return Optional.of(emCache);
        }

        try {
            esperarVez();
            log.info("[despacho] -> nominatim GET /search");

            NominatimResultadoDTO[] resultados = restClient.get()
                .uri(u -> u.path("/search")
                    .queryParam("q", endereco)
                    .queryParam("format", "json")
                    .queryParam("limit", 1)
                    .build())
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
            log.info("[despacho] <- nominatim 200 lat={} lng={}", coordenadas.latitude(), coordenadas.longitude());
            return Optional.of(coordenadas);

        } catch (RestClientException e) {
            log.warn("[despacho] xx nominatim sem resposta: {}", e.getMessage());
            return Optional.empty();
        }
    }

    // Política do Nominatim: no máximo 1 requisição por segundo
    private synchronized void esperarVez() {
        long espera = 1000 - (System.currentTimeMillis() - ultimaChamada);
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
