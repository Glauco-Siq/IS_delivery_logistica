package br.com.delivery.despacho.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** O front da Logística chama o Despacho pelo navegador; só as origens de CORS_ORIGENS passam. */
@SpringBootTest(properties = "cors.origens=http://localhost:5173, https://*.onrender.com")
@AutoConfigureMockMvc
class CorsConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void preflightDoFrontEhAceito() throws Exception {
        mockMvc.perform(options("/api/v1/despachos/3fa85f64-5717-4562-b3fc-2c963f66afa6/status")
                .header("Origin", "https://logistica-front.onrender.com")
                .header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "authorization, content-type, x-correlation-id"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://logistica-front.onrender.com"));
    }

    @Test
    void respostaNormalLevaOHeaderDeCors() throws Exception {
        mockMvc.perform(get("/saude").header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void recusaOrigemDesconhecida() throws Exception {
        mockMvc.perform(options("/api/v1/despachos")
                .header("Origin", "https://site-qualquer.example")
                .header("Access-Control-Request-Method", "POST"))
            .andExpect(status().isForbidden());
    }
}
