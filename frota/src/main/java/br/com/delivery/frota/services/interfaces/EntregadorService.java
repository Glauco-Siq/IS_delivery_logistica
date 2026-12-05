package br.com.delivery.frota.services.interfaces;

import br.com.delivery.frota.StatusEntregador;
import br.com.delivery.frota.entities.DTOs.EntregadorAtualizacaoDto;
import br.com.delivery.frota.entities.DTOs.EntregadorRequestDto;
import br.com.delivery.frota.entities.DTOs.EntregadorResponse;
import java.util.List;
import java.util.UUID;

public interface EntregadorService {
    EntregadorResponse cadastrarEntregador(EntregadorRequestDto entregadorRequestDto);

    List<EntregadorResponse> listarEntregadores();

    /** Lista filtrando pelo status; com {@code null} lista todos (RF-FRO-02). */
    List<EntregadorResponse> listarEntregadoresPorStatus(StatusEntregador statusEntregador);

    EntregadorResponse consultarEntregador(UUID idEntregador);

    EntregadorResponse atualizarDadosEntregador(UUID idEntregador, EntregadorAtualizacaoDto entregadorAtualizacaoDto);

    /** Altera o status respeitando RN-01, RN-02 e RN-07; transição proibida lança 409. */
    EntregadorResponse alterarStatusEntregador(UUID idEntregador, StatusEntregador statusEntregador);

    /** Inativa o entregador sem apagar o registro (RF-FRO-06). */
    void removerEntregador(UUID idEntregador);
}
