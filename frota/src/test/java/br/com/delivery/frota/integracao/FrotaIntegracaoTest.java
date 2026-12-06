package br.com.delivery.frota.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.Entregador;
import br.com.delivery.frota.repositories.EntregadorRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sobe a aplicação inteira (controller + service + JPA + H2) e exercita os
 * endpoints da seção 5.1 do documento de requisitos pelo HTTP.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrotaIntegracaoTest {

    private static final String URL = "/api/v1/entregadores";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntregadorRepository repository;

    @BeforeEach
    void limparBanco() {
        repository.deleteAll();
    }

    private UUID existente(String telefone, StatusEntregador status) {
        Entregador e = new Entregador();
        e.setNome("Entregador " + telefone);
        e.setTelefone(telefone);
        e.setTipoVeiculo("moto");
        e.setStatusEntregador(status);
        return repository.save(e).getId();
    }

    private StatusEntregador statusNoBanco(UUID id) {
        return repository.findById(id).orElseThrow().getStatusEntregador();
    }

    /** Fluxo combinado com o Perfis: o entregador é registrado na Frota com o mesmo id do Perfis. */
    @Test
    void registroComIdDoPerfisUsaOMesmoIdEmTodasAsRotas() throws Exception {
        UUID idPerfis = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "nome": "Carlos", "telefone": "81999990000", "veiculo": "moto"}
                """.formatted(idPerfis)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(idPerfis.toString()))
            .andExpect(jsonPath("$.status").value("disponivel"))
            .andExpect(jsonPath("$.placa").doesNotExist())
            .andExpect(jsonPath("$.criadoEm").value(org.hamcrest.Matchers.matchesPattern(
                "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z")));

        mockMvc.perform(get(URL + "/{id}", idPerfis)).andExpect(status().isOk());
        mockMvc.perform(patch(URL + "/{id}/status", idPerfis).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"inativo\"}"))
            .andExpect(status().isOk());
        mockMvc.perform(patch(URL + "/{id}/status", idPerfis).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"DISPONIVEL\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("disponivel"));

        // o Perfis reenviando o mesmo registro (ex.: retentativa) recebe 409
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"id": "%s", "nome": "Carlos", "telefone": "81911112222", "veiculo": "moto"}
                """.formatted(idPerfis)))
            .andExpect(status().isConflict());
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void registroSemIdGeraUmETelefoneDuplicadoDevolve409() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Ana", "telefone": "81988887777", "veiculo": "bicicleta", "cpf": "12345678900"}
                """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists());

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Outra Ana", "telefone": "81988887777", "veiculo": "moto"}
                """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("telefone")));
    }

    @Test
    void listaEFiltraPorStatus() throws Exception {
        existente("81900000001", StatusEntregador.DISPONIVEL);
        existente("81900000002", StatusEntregador.OCUPADO);
        existente("81900000003", StatusEntregador.INATIVO);

        mockMvc.perform(get(URL)).andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(get(URL).param("status", "disponivel")).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get(URL).param("status", "ocupado"))
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].status").value("ocupado"));
    }

    @Test
    void consultaEAtualizaDados() throws Exception {
        UUID id = existente("81900000001", StatusEntregador.DISPONIVEL);

        mockMvc.perform(put(URL + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Carlos Souza", "telefone": "81988887777", "veiculo": "bicicleta"}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.placa").doesNotExist());

        mockMvc.perform(get(URL + "/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nome").value("Carlos Souza"))
            .andExpect(jsonPath("$.veiculo").value("bicicleta"));
    }

    @Test
    void atualizarParaTelefoneDeOutroDevolve409() throws Exception {
        existente("81900000001", StatusEntregador.DISPONIVEL);
        UUID outro = existente("81900000002", StatusEntregador.DISPONIVEL);

        mockMvc.perform(put(URL + "/{id}", outro).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Ana", "telefone": "81900000001", "veiculo": "moto"}
                """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.erro").value(true));
    }

    @Test
    void consultaDeIdInexistenteDevolve404() throws Exception {
        mockMvc.perform(get(URL + "/{id}", UUID.randomUUID()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.erro").value(true));
    }

    /**
     * Reproduz exatamente as chamadas do FrotaClient do Despacho
     * (GET ?status=DISPONIVEL e PATCH com "OCUPADO"/"DISPONIVEL" como texto puro).
     */
    @Test
    void contratoUsadoPeloDespacho() throws Exception {
        UUID id = existente("81900000001", StatusEntregador.DISPONIVEL);

        mockMvc.perform(get(URL + "?status=DISPONIVEL").header("X-Correlation-Id", "pedido-42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id").value(id.toString()))
            .andExpect(jsonPath("$[0].nome").exists())
            .andExpect(jsonPath("$[0].status").exists());

        // aloca
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("\"OCUPADO\""))
            .andExpect(status().isOk());
        assertThat(statusNoBanco(id)).isEqualTo(StatusEntregador.OCUPADO);

        // outro despacho tenta o mesmo entregador: 409 para o Despacho tentar o próximo
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("\"OCUPADO\""))
            .andExpect(status().isConflict());
        mockMvc.perform(get(URL + "?status=DISPONIVEL")).andExpect(jsonPath("$", hasSize(0)));

        // conclui/cancela: libera
        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON).content("\"DISPONIVEL\""))
            .andExpect(status().isOk());
        assertThat(statusNoBanco(id)).isEqualTo(StatusEntregador.DISPONIVEL);
    }

    @Test
    void inativoNaoPodeSerAlocado() throws Exception {
        UUID id = existente("81900000001", StatusEntregador.INATIVO);

        mockMvc.perform(patch(URL + "/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"ocupado\"}"))
            .andExpect(status().isConflict());
        assertThat(statusNoBanco(id)).isEqualTo(StatusEntregador.INATIVO);
    }

    @Test
    void deleteInativaSemApagarERecusaQuemEstaEmEntrega() throws Exception {
        UUID livre = existente("81900000001", StatusEntregador.DISPONIVEL);
        UUID emEntrega = existente("81900000002", StatusEntregador.OCUPADO);

        mockMvc.perform(delete(URL + "/{id}", livre)).andExpect(status().isNoContent());
        mockMvc.perform(get(URL + "/{id}", livre))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("inativo"));

        mockMvc.perform(delete(URL + "/{id}", emEntrega)).andExpect(status().isConflict());
        assertThat(statusNoBanco(emEntrega)).isEqualTo(StatusEntregador.OCUPADO);
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void rotaDeSaude() throws Exception {
        mockMvc.perform(get("/saude"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.servico").value("frota"))
            .andExpect(jsonPath("$.status").value("UP"));
    }

    /**
     * Garante que o contrato OpenAPI é gerado com as rotas da seção 5.1 e salva uma cópia
     * em target/openapi/ (o CI publica como artefato para as outras equipes gerarem mocks).
     */
    @Test
    void contratoOpenApiPublicado() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/api/v1/entregadores/{id}/status")))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(yaml).contains("/api/v1/entregadores", "/api/v1/entregadores/{id}", "/saude");

        Path destino = Path.of("target", "openapi", "frota-openapi.yaml");
        Files.createDirectories(destino.getParent());
        Files.writeString(destino, yaml, StandardCharsets.UTF_8);
    }
}
