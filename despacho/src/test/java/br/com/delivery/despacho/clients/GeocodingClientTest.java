package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import br.com.delivery.despacho.entities.DTOs.CoordenadasDTO;
import java.io.IOException;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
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
}
