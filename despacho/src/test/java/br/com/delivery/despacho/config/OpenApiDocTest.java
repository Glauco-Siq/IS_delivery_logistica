package br.com.delivery.despacho.config;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * O Swagger do Despacho é a documentação que as outras equipes usam para integrar:
 * confere que as rotas delas aparecem agrupadas, com exemplos e com o formato de erro.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contratoMostraQuemChamaOQueComExemplos() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("Despacho - Equipe 4 (Logística)"))
            .andExpect(jsonPath("$.info.description", containsString("POST /api/v1/despachos")))
            .andExpect(jsonPath("$.externalDocs.url").value(OpenApiConfig.REPOSITORIO))
            .andExpect(jsonPath("$.tags[*].name", hasItem(OpenApiConfig.TAG_PEDIDOS)))
            .andExpect(jsonPath("$.paths['/api/v1/fretes/calcular'].post.tags[0]").value(OpenApiConfig.TAG_PEDIDOS))
            .andExpect(jsonPath("$.paths['/api/v1/despachos'].post.tags[0]").value(OpenApiConfig.TAG_PEDIDOS))
            .andExpect(jsonPath("$.paths['/api/v1/despachos/rastreio'].get.tags[0]").value(OpenApiConfig.TAG_ACOMPANHAMENTO))
            .andExpect(jsonPath("$.paths['/api/v1/despachos/atual'].get.tags[0]").value(OpenApiConfig.TAG_LOGISTICA))
            .andExpect(jsonPath("$.paths['/api/v1/despachos'].post.requestBody.content['application/json'].examples['Loja pelo Catálogo'].value.restauranteId")
                .value("7"))
            .andExpect(jsonPath("$.paths['/api/v1/despachos'].post.responses['422'].content['application/json'].schema['$ref']")
                .value(containsString("ErrorResponseDTO")))
            .andExpect(jsonPath("$.components.schemas.DespachoRequestDTO.required", hasItem("pedidoId")))
            .andExpect(jsonPath("$.components.schemas.FreteRequestDTO.properties.restauranteId.example").value("7"));
    }

    @Test
    void swaggerUiAbre() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
            .andExpect(status().isOk());
    }
}
