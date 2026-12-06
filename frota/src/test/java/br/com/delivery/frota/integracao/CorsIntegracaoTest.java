package br.com.delivery.frota.integracao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.frota.integracoes.PerfisClient;
import br.com.delivery.frota.integracoes.RbacClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * O front da Logística chama a Frota pelo navegador: o preflight (OPTIONS, sem token) passa
 * mesmo com token obrigatório, e só as origens de CORS_ORIGENS são aceitas.
 */
@SpringBootTest(properties = {
    "frota.seguranca.exigir-token=true",
    "cors.origens=http://localhost:5173, https://*.onrender.com"
})
@AutoConfigureMockMvc
class CorsIntegracaoTest {

    private static final String URL = "/api/v1/entregadores";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RbacClient rbacClient;

    @MockitoBean
    private PerfisClient perfisClient;

    @Test
    void preflightDoFrontPassaSemToken() throws Exception {
        mockMvc.perform(options(URL + "/3fa85f64-5717-4562-b3fc-2c963f66afa6/status")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "authorization, content-type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("PATCH")));
    }

    @Test
    void aceitaOrigemPorPadrao() throws Exception {
        mockMvc.perform(options(URL)
                .header("Origin", "https://logistica-front.onrender.com")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://logistica-front.onrender.com"));
    }

    @Test
    void recusaOrigemDesconhecida() throws Exception {
        mockMvc.perform(options(URL)
                .header("Origin", "https://site-qualquer.example")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void erroDeTokenTambemChegaAoFront() throws Exception {
        // Sem o header de CORS o navegador esconderia o 401 e o front não saberia que precisa logar
        mockMvc.perform(get(URL).header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
