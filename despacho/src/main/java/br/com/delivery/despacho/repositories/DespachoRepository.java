package br.com.delivery.despacho.repositories;

import br.com.delivery.despacho.entities.Despacho;
import br.com.delivery.despacho.entities.StatusDespacho;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DespachoRepository extends JpaRepository<Despacho, UUID> {

    Optional<Despacho> findByPedidoId(String pedidoId);

    /** A entrega mais recente do entregador que está em um dos status informados. */
    Optional<Despacho> findFirstByEntregadorIdAndStatusInOrderByCriadoEmDesc(UUID entregadorId,
                                                                            Collection<StatusDespacho> status);
}
