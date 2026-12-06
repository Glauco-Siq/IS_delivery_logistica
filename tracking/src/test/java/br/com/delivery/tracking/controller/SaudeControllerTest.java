package br.com.delivery.tracking.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.tracking.controller.SaudeController.SaudeResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Mesmo esquema dos outros testes do Tracking: o serviço não tem Spring Security em produção. */
@SpringBootTest
class SaudeControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void servicoEBancoNoArRespondem200() throws Exception {
        mockMvc.perform(get("/saude"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.servico").value("tracking"))
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.banco").value("UP"))
            .andExpect(jsonPath("$.verificadoEm").isNotEmpty());
    }

    @Test
    void bancoForaDoArResponde503() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class)))
            .thenThrow(new DataAccessResourceFailureException("Connection refused"));

        ResponseEntity<SaudeResponse> resposta = new SaudeController(jdbc).saude();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(resposta.getBody().status()).isEqualTo("DOWN");
        assertThat(resposta.getBody().banco()).isEqualTo("DOWN");
    }
}
