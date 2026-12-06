package br.com.delivery.tracking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "rastreios")
@Getter
@Setter
@NoArgsConstructor
public class Rastreio {

    @Id
    @Column(name = "despacho_id", length = 64)
    private String despachoId;

    @Column(name = "pedido_id", nullable = false, length = 64)
    private String pedidoId;

    @Column(name = "entregador_id", nullable = false, length = 64)
    private String entregadorId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;
}
