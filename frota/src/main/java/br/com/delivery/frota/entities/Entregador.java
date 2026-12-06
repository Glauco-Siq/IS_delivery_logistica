package br.com.delivery.frota.entities;

import br.com.delivery.frota.StatusEntregador;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
public class Entregador {
    /** Mesmo id do entregador no Perfis; gerado aqui só quando não é informado. */
    @Id
    private UUID id;
    @Column(unique = true)
    private String cpf;
    private String nome;
    @Column(unique = true)
    private String telefone;
    private String tipoVeiculo;
    private String placa;

    /** Gravado como texto: o ordinal quebraria o banco se a ordem do enum mudar. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusEntregador statusEntregador;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    /**
     * Controle de concorrência otimista: se dois despachos tentarem ocupar o mesmo
     * entregador ao mesmo tempo, só o primeiro grava; o segundo recebe 409.
     */
    @Version
    private Long versao;

    @PrePersist
    void antesDeCriar() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (criadoEm == null) {
            criadoEm = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        }
        if (statusEntregador == null) {
            statusEntregador = StatusEntregador.DISPONIVEL;
        }
    }
}
