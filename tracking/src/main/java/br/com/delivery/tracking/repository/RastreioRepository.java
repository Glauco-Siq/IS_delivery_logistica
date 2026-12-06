package br.com.delivery.tracking.repository;
import br.com.delivery.tracking.entity.Rastreio;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RastreioRepository extends JpaRepository<Rastreio, String> {
}
