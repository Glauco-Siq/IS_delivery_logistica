package br.com.delivery.tracking.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest
class LocalizacaoControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void latitudeForaDoIntervaloRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/entregas/desp-1/localizacoes")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": 95, \"longitude\": -34.87}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("latitude deve estar entre -90 e 90"));
    }

    @Test
    void jsonQuebradoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/entregas/desp-1/localizacoes")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\\\"latitude\\\": -8.06, \\\"longitude\\\": -34.87"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("Json inválido, verifique a sintaxe"));
    }

    @Test
    void localizacaoInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/v1/entregas/nao-existe/localizacao"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("A última localização do despacho de Id nao-existe não foi encontrada."));
    }

    @Test
    void registrarLocalizacaoRetorna201() throws Exception {
        mockMvc.perform(post("/api/v1/entregas/desp-201/localizacoes")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -8.063149, \"longitude\": -34.871139}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.despachoId").value("desp-201"))
            .andExpect(jsonPath("$.latitude").value(-8.063149))
            .andExpect(jsonPath("$.registradoEm").exists());
    }

    @Test
    void ultimaLocalizacaoDevolveAMaisRecente() throws Exception {
        registrar("desp-ultima", -8.0, -34.0, "2026-11-20T14:00:00Z");
        registrar("desp-ultima", -8.5, -34.5, "2026-11-20T14:05:00Z");

        mockMvc.perform(get("/api/v1/entregas/desp-ultima/localizacao"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.latitude").value(-8.5));
    }

    @Test
    void rastreamentoDevolveHistoricoEmOrdem() throws Exception {
        registrar("desp-historico", -8.2, -34.2, "2026-11-20T14:10:00Z");
        registrar("desp-historico", -8.1, -34.1, "2026-11-20T14:00:00Z");

        mockMvc.perform(get("/api/v1/entregas/desp-historico/rastreamento"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].latitude").value(-8.1))
            .andExpect(jsonPath("$[1].latitude").value(-8.2));
    }

    // Método auxiliar: registra uma posição (o "Arrange" dos testes acima)
    private void registrar(String despachoId, double lat, double lng, String registradoEm) throws Exception {
        mockMvc.perform(post("/api/v1/entregas/" + despachoId + "/localizacoes")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": " + lat + ", \"longitude\": " + lng
                    + ", \"registradoEm\": \"" + registradoEm + "\"}"))
            .andExpect(status().isCreated());
    }
}
