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
            .andExpect(jsonPath("$.erro").value("true"))
            .andExpect(jsonPath("$.mensagem").value("latitude deve estar entre -90 e 90"));
    }
}
