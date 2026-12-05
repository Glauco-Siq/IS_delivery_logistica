package br.com.delivery.despacho.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "despachos")
public class Despacho {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "pedido_id", nullable = false, unique = true, length = 128)
    private String pedidoId;

    /** Dono do pedido: vai no evento entrega.concluida para Notificações (Eq. 5). */
    @Column(name = "cliente_id", length = 128)
    private String clienteId;

    @Column(name = "entregador_id", nullable = false)
    private UUID entregadorId;

    @Column(name = "latitude_origem", nullable = false)
    private Double latitudeOrigem;

    @Column(name = "longitude_origem", nullable = false)
    private Double longitudeOrigem;

    @Column(name = "latitude_destino", nullable = false)
    private Double latitudeDestino;

    @Column(name = "longitude_destino", nullable = false)
    private Double longitudeDestino;

    @Column(name = "distancia_metros", nullable = false)
    private Integer distanciaMetros;

    @Column(name = "frete_centavos", nullable = false)
    private Integer freteCentavos;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StatusDespacho status;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @PrePersist
    protected void aoCriar() {
        Instant agora = Instant.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    @PreUpdate
    protected void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }
}
