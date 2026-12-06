package br.com.delivery.tracking.seguranca;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.tracking.exception.IdentidadeIndisponivelException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "tracking.seguranca.exigir-token=true")
class AutenticacaoInterceptorTest {

    private static final String POSICAO = "{\"latitude\": -8.06, \"longitude\": -34.87}";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private RbacClient rbac;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private void tokenComRole(String role) {
        when(rbac.validar(anyString())).thenReturn(new UsuarioAutenticado("conta-1", role, List.of()));
    }

    @Test
    void semTokenDa401ESemChamarORbac() throws Exception {
        mockMvc.perform(post("/api/v1/entregas/desp-a1/localizacoes")
                .contentType(MediaType.APPLICATION_JSON).content(POSICAO))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.erro").value(true));
        verify(rbac, never()).validar(anyString());
    }

    @Test
    void tokenSemBearerDa401() throws Exception {
        mockMvc.perform(get("/api/v1/entregas/desp-a1/rastreamento").header("Authorization", "abc"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void entregadorEnviaLocalizacao() throws Exception {
        tokenComRole("ENTREGADOR");
        mockMvc.perform(post("/api/v1/entregas/desp-a2/localizacoes")
                .header("Authorization", "Bearer abc")
                .contentType(MediaType.APPLICATION_JSON).content(POSICAO))
            .andExpect(status().isCreated());
    }

    @Test
    void clienteNaoEnviaLocalizacao() throws Exception {
        tokenComRole("CLIENTE");
        mockMvc.perform(post("/api/v1/entregas/desp-a3/localizacoes")
                .header("Authorization", "Bearer abc")
                .contentType(MediaType.APPLICATION_JSON).content(POSICAO))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void clienteAcompanhaRastreamento() throws Exception {
        tokenComRole("cliente"); // minuscula tambem vale
        mockMvc.perform(get("/api/v1/entregas/desp-a4/rastreamento").header("Authorization", "Bearer abc"))
            .andExpect(status().isOk());
    }

    @Test
    void entregadorNaoConsultaUltimaLocalizacao() throws Exception {
        tokenComRole("ENTREGADOR");
        mockMvc.perform(get("/api/v1/entregas/desp-a5/localizacao").header("Authorization", "Bearer abc"))
            .andExpect(status().isForbidden());
    }

    @Test
    void identidadeForaDoArDa503() throws Exception {
        when(rbac.validar(anyString())).thenThrow(new IdentidadeIndisponivelException("RBAC fora do ar"));
        mockMvc.perform(get("/api/v1/entregas/desp-a6/rastreamento").header("Authorization", "Bearer abc"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void criarRastreioNaoExigeToken() throws Exception {
        mockMvc.perform(post("/api/v1/rastreios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"despachoId\": \"desp-a7\", \"pedidoId\": \"ped-1\", \"entregadorId\": \"ent-1\"}"))
            .andExpect(status().isCreated());
    }
}
