package br.com.delivery.tracking.controller;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class RastreioControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void registrarRastreioRetorna201() throws Exception {
        mockMvc.perform(post("/api/v1/rastreios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"despachoId": "rast-201", "pedidoId": "ped-1", "entregadorId": "ent-1"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.despachoId").value("rast-201"))
            .andExpect(jsonPath("$.entregadorId").value("ent-1"));
    }

    @Test
    void registrarDuasVezesNaoDuplica() throws Exception {
        String corpo = """
            {"despachoId": "rast-idem", "pedidoId": "ped-2", "entregadorId": "ent-2"}
            """;

        mockMvc.perform(post("/api/v1/rastreios")
                .contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/rastreios")
                .contentType(MediaType.APPLICATION_JSON).content(corpo))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.despachoId").value("rast-idem"));
    }

    @Test
    void semEntregadorRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/rastreios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"despachoId": "rast-400", "pedidoId": "ped-3"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("entregadorId é obrigatório"));
    }

    @Test
    void rotaInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/v1/rota-que-nao-existe"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Rota não encontrada"));
    }

}
