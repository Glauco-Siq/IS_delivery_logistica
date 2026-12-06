package br.com.delivery.despacho.repositories;

import br.com.delivery.despacho.entities.Despacho;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DespachoRepository extends JpaRepository<Despacho, UUID> {

    Optional<Despacho> findByPedidoId(String pedidoId);
}
