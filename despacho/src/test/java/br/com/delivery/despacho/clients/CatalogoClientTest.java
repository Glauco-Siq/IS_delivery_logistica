package br.com.delivery.despacho.clients;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import br.com.delivery.despacho.clients.CatalogoClient.LocalRestaurante;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class CatalogoClientTest {

    private MockRestServiceServer server;

    private CatalogoClient criar(String rota) {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8005");
        server = MockRestServiceServer.bindTo(builder).build();
        CatalogoClient cliente = new CatalogoClient("http://localhost:8005", rota);
        ReflectionTestUtils.setField(cliente, "restClient", builder.build());
        return cliente;
    }

    @Test
    void leCoordenadasDoRestaurante() {
        CatalogoClient cliente = criar("/api/restaurantes/{id}");
        server.expect(requestTo("http://localhost:8005/api/restaurantes/7"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-Correlation-Id", org.hamcrest.Matchers.notNullValue()))
            .andRespond(withSuccess("""
                {"id": 7, "nome": "Pizzaria", "latitude": -8.8829, "longitude": -36.4966}
                """, MediaType.APPLICATION_JSON));

        Optional<LocalRestaurante> local = cliente.buscarLocal("7");

        assertTrue(local.isPresent());
        assertTrue(local.get().temCoordenadas());
        assertEquals(-8.8829, local.get().latitude());
        assertEquals(-36.4966, local.get().longitude());
        server.verify();
    }

    @Test
    void usaARotaConfigurada() {
        CatalogoClient cliente = criar("/v1/lojas/{id}/local");
        server.expect(requestTo("http://localhost:8005/v1/lojas/abc-1/local"))
            .andRespond(withSuccess("{\"endereco\": \"Av. Rui Barbosa, 1000, Garanhuns, PE\"}", MediaType.APPLICATION_JSON));

        assertEquals("Av. Rui Barbosa, 1000, Garanhuns, PE", cliente.buscarLocal("abc-1").orElseThrow().endereco());
        server.verify();
    }

    @Test
    void restauranteInexistenteDevolveVazio() {
        CatalogoClient cliente = criar("/api/restaurantes/{id}");
        server.expect(requestTo("http://localhost:8005/api/restaurantes/99"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertTrue(cliente.buscarLocal("99").isEmpty());
        server.verify();
    }

    @Test
    void catalogoForaDoArSobeOErro() {
        CatalogoClient cliente = criar("/api/restaurantes/{id}");
        server.expect(requestTo("http://localhost:8005/api/restaurantes/7"))
            .andRespond(withServerError());

        assertThrows(RestClientException.class, () -> cliente.buscarLocal("7"));
    }

    @Test
    void montaOEnderecoDeUmObjetoSemOComplemento() {
        LocalRestaurante local = CatalogoClient.lerLocal(Map.of(
            "id", 7,
            "endereco", Map.of(
                "logradouro", "Avenida Rui Barbosa",
                "numero", 1000,
                "complemento", "Loja 2",
                "bairro", "Heliópolis",
                "cidade", "Garanhuns",
                "uf", "PE")));

        assertFalse(local.temCoordenadas());
        assertEquals("Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE", local.endereco());
    }

    @Test
    void leCoordenadasDentroDoEndereco() {
        LocalRestaurante local = CatalogoClient.lerLocal(Map.of(
            "endereco", Map.of("rua", "Rua A", "cidade", "Garanhuns", "lat", "-8.88", "lng", -36.49)));

        assertEquals(-8.88, local.latitude());
        assertEquals(-36.49, local.longitude());
        assertEquals("Rua A, Garanhuns", local.endereco());
    }

    @Test
    void camposDeEnderecoNoTopo() {
        LocalRestaurante local = CatalogoClient.lerLocal(Map.of(
            "rua", "Rua Dom José", "numero", "100", "cidade", "Garanhuns", "estado", "PE"));

        assertEquals("Rua Dom José, 100, Garanhuns, PE", local.endereco());
    }

    @Test
    void semNenhumDadoDeLocal() {
        LocalRestaurante local = CatalogoClient.lerLocal(Map.of("id", 7, "nome", "Pizzaria"));

        assertFalse(local.temCoordenadas());
        assertFalse(local.temEndereco());
    }

    @Test
    void leARespostaRealDoServicoDeRestaurantes() {
        CatalogoClient cliente = criar("/api/restaurantes/{id}");
        server.expect(requestTo("http://localhost:8005/api/restaurantes/7"))
            .andRespond(withSuccess("""
                {
                  "restauranteId": 7,
                  "restauranteNome": "Pizzaria do Centro",
                  "restauranteDesc": "Pizzas",
                  "logradouro": "Avenida Rui Barbosa",
                  "numero": "1000",
                  "complemento": "Loja 2",
                  "bairro": "Heliópolis",
                  "cidade": "Garanhuns",
                  "estado": "PE",
                  "cep": "55296-000",
                  "restauranteTelefone": "8737610000",
                  "urlImagem": null,
                  "ownerUserId": "6f1c2a9e-1b2d-4c3e-8f4a-5b6c7d8e9f01",
                  "statusRestaurante": "ABERTO",
                  "categoriaRestaurante": "PIZZARIA",
                  "taxaEntrega": 550,
                  "pedidoMinimo": null,
                  "tempoEstimadoMin": 30,
                  "tempoEstimadoMax": 45,
                  "abertoAgora": true
                }
                """, MediaType.APPLICATION_JSON));

        LocalRestaurante local = cliente.buscarLocal("7").orElseThrow();

        assertFalse(local.temCoordenadas());
        assertEquals("Avenida Rui Barbosa, 1000, Heliópolis, Garanhuns, PE", local.endereco());
        server.verify();
    }
}
