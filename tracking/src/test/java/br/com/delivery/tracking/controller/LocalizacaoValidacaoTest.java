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

/**
 * Regras de validação do POST de localização que ainda não tinham teste,
 * e o histórico de um despacho que ainda não tem posições.
 */
@SpringBootTest
class LocalizacaoValidacaoTest {

    private static final String URL = "/api/v1/entregas/desp-validacao/localizacoes";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void semLatitudeRetorna400() throws Exception {
        mockMvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"longitude\": -34.87}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("latitude é obrigatória"));
    }

    @Test
    void semLongitudeRetorna400() throws Exception {
        mockMvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -8.06}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("longitude é obrigatória"));
    }

    @Test
    void longitudeForaDoIntervaloRetorna400() throws Exception {
        mockMvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -8.06, \"longitude\": -181}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(true))
            .andExpect(jsonPath("$.mensagem").value("longitude deve estar entre -180 e 180"));
    }

    @Test
    void latitudeNoLimiteExatoEhAceita() throws Exception {
        mockMvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -90, \"longitude\": 180}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.latitude").value(-90.0))
            .andExpect(jsonPath("$.longitude").value(180.0));
    }

    @Test
    void rastreamentoDeDespachoSemPosicoesDevolveListaVazia() throws Exception {
        mockMvc.perform(get("/api/v1/entregas/desp-sem-posicoes/rastreamento"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }
}
