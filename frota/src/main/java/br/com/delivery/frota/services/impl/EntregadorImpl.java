package br.com.delivery.frota.services.impl;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.entities.DTOs.mappers.EntregadorMapper;
import br.com.delivery.frota.entities.Entregador;
import br.com.delivery.frota.exceptions.ConflitoEstadoException;
import br.com.delivery.frota.exceptions.RecursoNaoEncontradoException;
import br.com.delivery.frota.integracoes.DadosEntregadorIdentidade;
import br.com.delivery.frota.integracoes.PerfisClient;
import br.com.delivery.frota.repositories.EntregadorRepository;
import br.com.delivery.frota.services.interfaces.EntregadorService;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EntregadorImpl implements EntregadorService {
    private final EntregadorRepository entregadorRepository;
    private final EntregadorMapper entregadorMapper;
    private final PerfisClient perfisClient;

    /**
     * Cadastro manual pelo ADMIN (RF-FRO-01 / RF-FRO-07). O caminho normal é a importação
     * automática da Identidade (ver {@link #importarDaIdentidade}); aqui o id, se informado,
     * deve ser o mesmo UUID do perfil na Identidade.
     */
    @Override
    @Transactional
    public EntregadorResponse cadastrarEntregador(EntregadorRequestDto dados) {
        String telefone = dados.telefone().trim();
        String cpf = textoOuNulo(dados.cpf());

        if (dados.id() != null && entregadorRepository.existsById(dados.id())) {
            throw new ConflitoEstadoException("Ja existe um entregador registrado com este id.");
        }
        if (entregadorRepository.existsByTelefone(telefone)) {
            throw new ConflitoEstadoException("Ja existe um entregador cadastrado com o telefone informado.");
        }
        if (cpf != null && entregadorRepository.existsByCpf(cpf)) {
            throw new ConflitoEstadoException("Ja existe um entregador cadastrado com o cpf informado.");
        }

        Entregador entregador = new Entregador();
        entregador.setId(dados.id() != null ? dados.id() : UUID.randomUUID());
        entregador.setCpf(cpf);
        entregador.setNome(dados.nome().trim());
        entregador.setTelefone(telefone);
        entregador.setTipoVeiculo(dados.veiculo().trim());
        entregador.setPlaca(textoOuNulo(dados.placa()));
        entregador.setStatusEntregador(StatusEntregador.DISPONIVEL);

        Entregador salvo = entregadorRepository.save(entregador);
        log.info("Frota: entregador {} registrado como '{}'{}", salvo.getId(), StatusEntregador.DISPONIVEL.getValor(),
            dados.id() != null ? " (id informado)" : " (id gerado pela Frota)");
        return entregadorMapper.entityToResponseDto(salvo);
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntregadorResponse> listarEntregadores() {
        List<Entregador> entregadoresList = entregadorRepository.findAll();
        return entregadoresList.stream().map(entregadorMapper::entityToResponseDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntregadorResponse> listarEntregadoresPorStatus(StatusEntregador statusEntregador) {
        if (statusEntregador == null) {
            return listarEntregadores();
        }
        List<Entregador> entregadoresList = entregadorRepository.findByStatusEntregador(statusEntregador);
        log.info("Frota: listando entregadores com status '{}' ({} encontrados)", statusEntregador.getValor(), entregadoresList.size());
        return entregadoresList.stream().map(entregadorMapper::entityToResponseDto).collect(Collectors.toList());
    }

    /** Se o entregador ainda não está na Frota, busca os dados na Identidade e registra. */
    @Override
    @Transactional
    public EntregadorResponse consultarEntregador(UUID idEntregador) {
        return entregadorMapper.entityToResponseDto(buscarOuImportar(idEntregador));
    }

    @Override
    @Transactional
    public EntregadorResponse atualizarDadosEntregador(UUID idEntregador, EntregadorAtualizacaoDto dados) {
        Entregador entregador = buscarOuFalhar(idEntregador);

        String telefone = dados.telefone().trim();
        if (entregadorRepository.existsByTelefoneAndIdNot(telefone, idEntregador)) {
            throw new ConflitoEstadoException("Ja existe outro entregador cadastrado com o telefone informado.");
        }

        entregador.setNome(dados.nome().trim());
        entregador.setTelefone(telefone);
        entregador.setTipoVeiculo(dados.veiculo().trim());
        entregador.setPlaca(textoOuNulo(dados.placa()));

        Entregador entregadorAtualizado = entregadorRepository.save(entregador);
        log.info("Frota: dados do entregador {} atualizados", idEntregador);
        return entregadorMapper.entityToResponseDto(entregadorAtualizado);
    }

    @Override
    @Transactional
    public EntregadorResponse alterarStatusEntregador(UUID idEntregador, StatusEntregador novoStatus) {
        Entregador entregador = buscarOuImportar(idEntregador);
        StatusEntregador statusAtual = entregador.getStatusEntregador();

        String motivo = statusAtual.motivoTransicaoProibida(novoStatus);
        if (motivo != null) {
            log.warn("Frota: alteracao de status recusada para o entregador {} ({} -> {}): {}",
                idEntregador, statusAtual.getValor(), novoStatus.getValor(), motivo);
            throw new ConflitoEstadoException(motivo);
        }
        if (statusAtual == novoStatus) {
            return entregadorMapper.entityToResponseDto(entregador);
        }

        entregador.setStatusEntregador(novoStatus);
        Entregador entregadorAtualizado = entregadorRepository.save(entregador);
        log.info("Frota: entregador {} mudou de '{}' para '{}'", idEntregador, statusAtual.getValor(), novoStatus.getValor());
        return entregadorMapper.entityToResponseDto(entregadorAtualizado);
    }

    /**
     * RF-FRO-06: o entregador é inativado (exclusão lógica), nunca apagado,
     * para não quebrar o histórico de despachos que referenciam o seu id.
     */
    @Override
    @Transactional
    public void removerEntregador(UUID idEntregador) {
        alterarStatusEntregador(idEntregador, StatusEntregador.INATIVO);
    }

    private Entregador buscarOuFalhar(UUID idEntregador) {
        return entregadorRepository.findById(idEntregador)
            .orElseThrow(() -> new RecursoNaoEncontradoException("Entregador nao encontrado."));
    }

    private Entregador buscarOuImportar(UUID idEntregador) {
        return entregadorRepository.findById(idEntregador)
            .orElseGet(() -> importarDaIdentidade(idEntregador));
    }

    /**
     * O cadastro do entregador é da Identidade (Equipe 1): na primeira vez que a Frota vê o id,
     * consulta o Perfis por M2M e guarda só os dados mínimos combinados. Nasce 'inativo'
     * e só entra na fila do Despacho quando ficar 'disponivel'.
     */
    private Entregador importarDaIdentidade(UUID idEntregador) {
        DadosEntregadorIdentidade dados = perfisClient.buscarEntregador(idEntregador)
            .orElseThrow(() -> new RecursoNaoEncontradoException("Entregador nao encontrado."));

        String telefone = textoOuNulo(dados.telefone());
        if (telefone != null && entregadorRepository.existsByTelefone(telefone)) {
            throw new ConflitoEstadoException(
                "O telefone deste entregador na Identidade ja pertence a outro entregador da Frota.");
        }

        Entregador entregador = new Entregador();
        entregador.setId(idEntregador);
        entregador.setNome(textoOuNulo(dados.nome()));
        entregador.setTelefone(telefone);
        entregador.setTipoVeiculo(textoOuNulo(dados.veiculo()));
        entregador.setPlaca(textoOuNulo(dados.placa()));
        entregador.setCriadoEm(dados.criadoEmUtc());
        entregador.setStatusEntregador(StatusEntregador.INATIVO);

        Entregador salvo = entregadorRepository.save(entregador);
        log.info("Frota: entregador {} importado da Identidade com status '{}'",
            idEntregador, StatusEntregador.INATIVO.getValor());
        return salvo;
    }
}
