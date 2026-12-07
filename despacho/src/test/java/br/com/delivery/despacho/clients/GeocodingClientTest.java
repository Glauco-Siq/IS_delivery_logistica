package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import br.com.delivery.despacho.entities.DTOs.CoordenadasDTO;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeocodingClientTest {

    private GeocodingClient geocodingClient;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://nominatim.teste");
        server = MockRestServiceServer.bindTo(builder).build();
        geocodingClient = new GeocodingClient("http://nominatim.teste", "teste");
        ReflectionTestUtils.setField(geocodingClient, "restClient", builder.build());
    }

    @Test
    void deveConverterEnderecoEmCoordenadas() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[{\"lat\":\"-8.0592486\",\"lon\":\"-34.8798363\"}]",
                MediaType.APPLICATION_JSON));

        Optional<CoordenadasDTO> resultado = geocodingClient.buscar("Rua da Aurora, 100, Recife");

        assertTrue(resultado.isPresent());
        assertEquals(-8.0592486, resultado.get().latitude());
        assertEquals(-34.8798363, resultado.get().longitude());
        server.verify();
    }

    @Test
    void deveUsarCacheNaSegundaBusca() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[{\"lat\":\"-8.05\",\"lon\":\"-34.87\"}]",
                MediaType.APPLICATION_JSON));

        geocodingClient.buscar("Rua da Aurora, 100, Recife");
        Optional<CoordenadasDTO> segunda = geocodingClient.buscar("Rua da Aurora, 100, Recife");

        assertTrue(segunda.isPresent());
        server.verify();
    }

    @Test
    void deveRetornarVazioQuandoEnderecoNaoExistir() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertTrue(geocodingClient.buscar("Endereco que nao existe").isEmpty());
        server.verify();
    }

    @Test
    void deveRetornarVazioQuandoNominatimNaoResponder() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(request -> { throw new IOException("Connection refused"); });

        assertTrue(geocodingClient.buscar("Rua da Aurora, 100, Recife").isEmpty());
    }

    @Test
    void deveProcurarSoNoBrasilComOEnderecoSemEspacosSobrando() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andExpect(queryParam("q", "Rua%20do%20Cliente,%20120,%20Garanhuns"))
            .andExpect(queryParam("countrycodes", "br"))
            .andExpect(queryParam("limit", "1"))
            .andRespond(withSuccess("[{\"lat\":\"-8.89\",\"lon\":\"-36.48\"}]", MediaType.APPLICATION_JSON));

        assertTrue(geocodingClient.buscar("  Rua do Cliente,   120,\tGaranhuns ").isPresent());
        server.verify();
    }

    @Test
    void semPaisesConfiguradosProcuraNoMundoTodo() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://nominatim.teste");
        MockRestServiceServer outroServidor = MockRestServiceServer.bindTo(builder).build();
        GeocodingClient semPais = new GeocodingClient("http://nominatim.teste", "teste", " ");
        ReflectionTestUtils.setField(semPais, "restClient", builder.build());
        outroServidor.expect(requestTo(Matchers.not(Matchers.containsString("countrycodes"))))
            .andRespond(withSuccess("[{\"lat\":\"38.72\",\"lon\":\"-9.14\"}]", MediaType.APPLICATION_JSON));

        assertTrue(semPais.buscar("Praca do Comercio, Lisboa").isPresent());
        outroServidor.verify();
    }

    @Test
    void enderecosQueSoMudamMaiusculasOuEspacosUsamOMesmoCache() {
        server.expect(ExpectedCount.once(), requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[{\"lat\":\"-8.05\",\"lon\":\"-34.87\"}]", MediaType.APPLICATION_JSON));

        geocodingClient.buscar("Rua da Aurora, 100, Recife");
        assertTrue(geocodingClient.buscar("RUA DA AURORA,  100, recife").isPresent());
        server.verify();
    }

    @Test
    void cacheGuardaNoMaximoOsEnderecosMaisRecentes() {
        ReflectionTestUtils.setField(geocodingClient, "intervaloMinimoMs", 0L);
        server.expect(ExpectedCount.times(GeocodingClient.TAMANHO_CACHE + 1),
                requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[{\"lat\":\"-8.05\",\"lon\":\"-34.87\"}]", MediaType.APPLICATION_JSON));

        for (int i = 0; i <= GeocodingClient.TAMANHO_CACHE; i++) {
            geocodingClient.buscar("Rua " + i);
        }

        @SuppressWarnings("unchecked")
        Map<String, CoordenadasDTO> cache = (Map<String, CoordenadasDTO>) ReflectionTestUtils.getField(geocodingClient, "cache");
        assertEquals(GeocodingClient.TAMANHO_CACHE, cache.size());
        assertFalse(cache.containsKey("rua 0"));
        assertTrue(cache.containsKey("rua " + GeocodingClient.TAMANHO_CACHE));
        server.verify();
    }

    @Test
    void deveRetornarVazioQuandoNominatimDevolverCoordenadaInvalida() {
        server.expect(requestTo(Matchers.startsWith("http://nominatim.teste/search")))
            .andRespond(withSuccess("[{\"lat\":\"abc\",\"lon\":\"-34.87\"}]", MediaType.APPLICATION_JSON));

        assertTrue(geocodingClient.buscar("Rua da Aurora, 100, Recife").isEmpty());
        server.verify();
    }
}
