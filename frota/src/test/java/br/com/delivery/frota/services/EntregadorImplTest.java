package br.com.delivery.frota.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.entities.DTOs.mappers.EntregadorMapper;
import br.com.delivery.frota.entities.Entregador;
import br.com.delivery.frota.exceptions.ConflitoEstadoException;
import br.com.delivery.frota.exceptions.RecursoNaoEncontradoException;
import br.com.delivery.frota.exceptions.ServicoIndisponivelException;
import br.com.delivery.frota.integracoes.DadosEntregadorIdentidade;
import br.com.delivery.frota.integracoes.PerfisClient;
import java.time.Instant;
import br.com.delivery.frota.repositories.EntregadorRepository;
import br.com.delivery.frota.services.impl.EntregadorImpl;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EntregadorImplTest {

    @Mock
    private EntregadorRepository repository;

    @Mock
    private PerfisClient perfisClient;

    private EntregadorImpl service;

    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new EntregadorImpl(repository, new EntregadorMapper(), perfisClient);
    }

    private Entregador entregador(StatusEntregador status) {
        Entregador e = new Entregador();
        e.setId(id);
        e.setCpf("12345678900");
        e.setNome("Carlos");
        e.setTelefone("81999990000");
        e.setTipoVeiculo("moto");
        e.setPlaca("ABC1D23");
        e.setStatusEntregador(status);
        return e;
    }

    private void salvarDevolveOProprio() {
        when(repository.save(any(Entregador.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Nested
    class Cadastro {

        private final UUID idPerfis = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");

        private EntregadorRequestDto request(UUID idInformado, String cpf, String placa) {
            return new EntregadorRequestDto(idInformado, " Carlos ", " 81999990000 ", " moto ", placa, cpf);
        }

        @Test
        void usaOIdEnviadoPeloPerfisENasceDisponivel() {
            salvarDevolveOProprio();

            EntregadorResponse response = service.cadastrarEntregador(request(idPerfis, "12345678900", "ABC1D23"));

            assertThat(response.id()).isEqualTo(idPerfis);
            assertThat(response.status()).isEqualTo(StatusEntregador.DISPONIVEL);
            assertThat(response.nome()).isEqualTo("Carlos");
            assertThat(response.telefone()).isEqualTo("81999990000");
            assertThat(response.veiculo()).isEqualTo("moto");
            assertThat(response.placa()).isEqualTo("ABC1D23");
        }

        @Test
        void geraIdQuandoNaoInformado() {
            salvarDevolveOProprio();

            EntregadorResponse response = service.cadastrarEntregador(request(null, null, null));

            assertThat(response.id()).isNotNull();
            verify(repository, never()).existsById(any());
        }

        @Test
        void cpfEPlacaSaoOpcionais() {
            salvarDevolveOProprio();

            service.cadastrarEntregador(request(idPerfis, "  ", ""));

            ArgumentCaptor<Entregador> captor = ArgumentCaptor.forClass(Entregador.class);
            verify(repository).save(captor.capture());
            assertThat(captor.getValue().getCpf()).isNull();
            assertThat(captor.getValue().getPlaca()).isNull();
            verify(repository, never()).existsByCpf(any());
        }

        @Test
        void recusaIdJaRegistrado() {
            when(repository.existsById(idPerfis)).thenReturn(true);

            assertThatThrownBy(() -> service.cadastrarEntregador(request(idPerfis, null, null)))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("id");
            verify(repository, never()).save(any());
        }

        @Test
        void recusaTelefoneDuplicado() {
            when(repository.existsByTelefone("81999990000")).thenReturn(true);

            assertThatThrownBy(() -> service.cadastrarEntregador(request(idPerfis, null, null)))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("telefone");
            verify(repository, never()).save(any());
        }

        @Test
        void recusaCpfDuplicado() {
            when(repository.existsByCpf("12345678900")).thenReturn(true);

            assertThatThrownBy(() -> service.cadastrarEntregador(request(idPerfis, "12345678900", null)))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("cpf");
            verify(repository, never()).save(any());
        }
    }

    @Nested
    class Listagem {

        @Test
        void listaTodos() {
            when(repository.findAll()).thenReturn(List.of(entregador(StatusEntregador.DISPONIVEL),
                entregador(StatusEntregador.INATIVO)));

            assertThat(service.listarEntregadores()).hasSize(2);
        }

        @Test
        void semFiltroListaTodos() {
            when(repository.findAll()).thenReturn(List.of(entregador(StatusEntregador.OCUPADO)));

            assertThat(service.listarEntregadoresPorStatus(null)).hasSize(1);
            verify(repository, never()).findByStatusEntregador(any());
        }

        @Test
        void filtraPorStatus() {
            when(repository.findByStatusEntregador(StatusEntregador.DISPONIVEL))
                .thenReturn(List.of(entregador(StatusEntregador.DISPONIVEL)));

            List<EntregadorResponse> resultado = service.listarEntregadoresPorStatus(StatusEntregador.DISPONIVEL);

            assertThat(resultado).extracting(EntregadorResponse::status).containsOnly(StatusEntregador.DISPONIVEL);
        }
    }

    @Nested
    class Consulta {

        @Test
        void encontraPeloId() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));

            assertThat(service.consultarEntregador(id).id()).isEqualTo(id);
        }

        @Test
        void lanca404QuandoNaoExiste() {
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarEntregador(id))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    @Nested
    class Atualizacao {

        @Test
        void atualizaDadosComTrim() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));
            salvarDevolveOProprio();

            EntregadorResponse response = service.atualizarDadosEntregador(id,
                new EntregadorAtualizacaoDto(" Carlos Souza ", " 81988887777 ", " carro ", " XYZ9A87 "));

            assertThat(response.nome()).isEqualTo("Carlos Souza");
            assertThat(response.telefone()).isEqualTo("81988887777");
            assertThat(response.veiculo()).isEqualTo("carro");
            assertThat(response.placa()).isEqualTo("XYZ9A87");
        }

        @Test
        void placaEhOpcional() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));
            salvarDevolveOProprio();

            assertThat(service.atualizarDadosEntregador(id,
                new EntregadorAtualizacaoDto("Carlos", "81999990000", "bicicleta", null)).placa()).isNull();
            assertThat(service.atualizarDadosEntregador(id,
                new EntregadorAtualizacaoDto("Carlos", "81999990000", "bicicleta", "  ")).placa()).isNull();
        }

        @Test
        void recusaTelefoneDeOutroEntregador() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));
            when(repository.existsByTelefoneAndIdNot("81911112222", id)).thenReturn(true);

            assertThatThrownBy(() -> service.atualizarDadosEntregador(id,
                new EntregadorAtualizacaoDto("Carlos", "81911112222", "moto", null)))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("telefone");
            verify(repository, never()).save(any());
        }

        @Test
        void lanca404QuandoNaoExiste() {
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.atualizarDadosEntregador(id,
                new EntregadorAtualizacaoDto("Carlos", "81999990000", "moto", null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    @Nested
    class AlteracaoDeStatus {

        @Test
        void ocupaEntregadorDisponivel() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));
            salvarDevolveOProprio();

            assertThat(service.alterarStatusEntregador(id, StatusEntregador.OCUPADO).status())
                .isEqualTo(StatusEntregador.OCUPADO);
        }

        @Test
        void liberaEntregadorOcupado() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.OCUPADO)));
            salvarDevolveOProprio();

            assertThat(service.alterarStatusEntregador(id, StatusEntregador.DISPONIVEL).status())
                .isEqualTo(StatusEntregador.DISPONIVEL);
        }

        @Test
        void mesmoStatusEhIdempotenteENaoGrava() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));

            assertThat(service.alterarStatusEntregador(id, StatusEntregador.DISPONIVEL).status())
                .isEqualTo(StatusEntregador.DISPONIVEL);
            verify(repository, never()).save(any());
        }

        @Test
        void recusaOcuparQuemJaEstaOcupado() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.OCUPADO)));

            assertThatThrownBy(() -> service.alterarStatusEntregador(id, StatusEntregador.OCUPADO))
                .isInstanceOf(ConflitoEstadoException.class);
            verify(repository, never()).save(any());
        }

        @Test
        void recusaOcuparInativo() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.INATIVO)));

            assertThatThrownBy(() -> service.alterarStatusEntregador(id, StatusEntregador.OCUPADO))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("inativo");
        }

        @Test
        void lanca404QuandoNaoExiste() {
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.alterarStatusEntregador(id, StatusEntregador.OCUPADO))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    @Nested
    class Remocao {

        @Test
        void inativaSemApagar() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));
            salvarDevolveOProprio();

            service.removerEntregador(id);

            ArgumentCaptor<Entregador> captor = ArgumentCaptor.forClass(Entregador.class);
            verify(repository).save(captor.capture());
            assertThat(captor.getValue().getStatusEntregador()).isEqualTo(StatusEntregador.INATIVO);
            verify(repository, never()).delete(any());
            verify(repository, never()).deleteById(any());
        }

        @Test
        void recusaInativarEntregadorEmEntrega() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.OCUPADO)));

            assertThatThrownBy(() -> service.removerEntregador(id))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("em entrega");
        }

        @Test
        void lanca404QuandoNaoExiste() {
            when(repository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.removerEntregador(id))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    /** Entregador que ainda não está na Frota: os dados vêm da Identidade (M2M). */
    @Nested
    class ImportacaoDaIdentidade {

        private DadosEntregadorIdentidade daIdentidade(String telefone, String criadoEm) {
            return new DadosEntregadorIdentidade(id, " Joao ", telefone, "moto", " ", criadoEm);
        }

        @Test
        void consultaImportaComoInativoComDataDaIdentidade() {
            when(repository.findById(id)).thenReturn(Optional.empty());
            when(perfisClient.buscarEntregador(id))
                .thenReturn(Optional.of(daIdentidade("87999990000", "2026-12-05T12:00:00.123456Z")));
            salvarDevolveOProprio();

            EntregadorResponse response = service.consultarEntregador(id);

            assertThat(response.id()).isEqualTo(id);
            assertThat(response.nome()).isEqualTo("Joao");
            assertThat(response.telefone()).isEqualTo("87999990000");
            assertThat(response.veiculo()).isEqualTo("moto");
            assertThat(response.placa()).isNull();
            assertThat(response.status()).isEqualTo(StatusEntregador.INATIVO);
            assertThat(response.criadoEm()).isEqualTo(Instant.parse("2026-12-05T12:00:00Z"));
            ArgumentCaptor<Entregador> captor = ArgumentCaptor.forClass(Entregador.class);
            verify(repository).save(captor.capture());
            assertThat(captor.getValue().getCpf()).isNull();
        }

        @Test
        void entregadorFicaDisponivelNaPrimeiraVez() {
            when(repository.findById(id)).thenReturn(Optional.empty());
            when(perfisClient.buscarEntregador(id)).thenReturn(Optional.of(daIdentidade("87999990000", null)));
            salvarDevolveOProprio();

            EntregadorResponse response = service.alterarStatusEntregador(id, StatusEntregador.DISPONIVEL);

            assertThat(response.status()).isEqualTo(StatusEntregador.DISPONIVEL);
            // importa (inativo) e depois muda para disponivel
            verify(repository, org.mockito.Mockito.times(2)).save(any(Entregador.class));
        }

        @Test
        void naoExisteNaIdentidadeDa404() {
            when(repository.findById(id)).thenReturn(Optional.empty());
            when(perfisClient.buscarEntregador(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarEntregador(id))
                .isInstanceOf(RecursoNaoEncontradoException.class);
            verify(repository, never()).save(any());
        }

        @Test
        void telefoneDeOutroEntregadorDa409() {
            when(repository.findById(id)).thenReturn(Optional.empty());
            when(perfisClient.buscarEntregador(id)).thenReturn(Optional.of(daIdentidade("87999990000", null)));
            when(repository.existsByTelefone("87999990000")).thenReturn(true);

            assertThatThrownBy(() -> service.consultarEntregador(id))
                .isInstanceOf(ConflitoEstadoException.class)
                .hasMessageContaining("telefone");
            verify(repository, never()).save(any());
        }

        @Test
        void identidadeForaDoArPropaga503() {
            when(repository.findById(id)).thenReturn(Optional.empty());
            when(perfisClient.buscarEntregador(id)).thenThrow(new ServicoIndisponivelException("fora do ar"));

            assertThatThrownBy(() -> service.alterarStatusEntregador(id, StatusEntregador.DISPONIVEL))
                .isInstanceOf(ServicoIndisponivelException.class);
        }

        @Test
        void quemJaEstaNaFrotaNaoConsultaAIdentidade() {
            when(repository.findById(id)).thenReturn(Optional.of(entregador(StatusEntregador.DISPONIVEL)));

            service.consultarEntregador(id);

            verify(perfisClient, never()).buscarEntregador(any());
        }
    }
}
