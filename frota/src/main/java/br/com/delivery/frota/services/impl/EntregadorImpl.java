package br.com.delivery.frota.services.impl;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import br.com.delivery.frota.entities.DTOs.mappers.EntregadorMapper;
import br.com.delivery.frota.entities.Entregador;
import br.com.delivery.frota.exceptions.ConflitoEstadoException;
import br.com.delivery.frota.exceptions.RecursoNaoEncontradoException;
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

    @Override
    public EntregadorResponse cadastrarEntregador(EntregadorRequestDto entregadorRequestDto) {
        if (entregadorRepository.existsByCpf(entregadorRequestDto.getCpf())){
            throw new IllegalArgumentException("Não é permitida a criação de outro entregador com o mesmo cpf.");
        }
        if (entregadorRepository.existsByTelefone(entregadorRequestDto.getTelefone())){
            throw new IllegalArgumentException("Não é permitida a criação de outro entregador com o mesmo telefone.");
        }

        Entregador entregador = new Entregador();
        entregador.setCpf(entregadorRequestDto.getCpf());
        entregador.setNome(entregadorRequestDto.getNome());
        entregador.setTelefone(entregadorRequestDto.getTelefone());
        entregador.setTipoVeiculo(entregadorRequestDto.getTipoVeiculo());
        entregador.setPlaca(entregadorRequestDto.getPlaca());
        entregador.setStatusEntregador(StatusEntregador.DISPONIVEL);
        entregadorRepository.save(entregador);
        return entregadorMapper.entityToResponseDto(entregador);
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

    @Override
    @Transactional(readOnly = true)
    public EntregadorResponse consultarEntregador(UUID idEntregador) {
        return entregadorMapper.entityToResponseDto(buscarOuFalhar(idEntregador));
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
        entregador.setPlaca(dados.placa() == null || dados.placa().isBlank() ? null : dados.placa().trim());

        Entregador entregadorAtualizado = entregadorRepository.save(entregador);
        log.info("Frota: dados do entregador {} atualizados", idEntregador);
        return entregadorMapper.entityToResponseDto(entregadorAtualizado);
    }

    @Override
    @Transactional
    public EntregadorResponse alterarStatusEntregador(UUID idEntregador, StatusEntregador novoStatus) {
        Entregador entregador = buscarOuFalhar(idEntregador);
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
}
