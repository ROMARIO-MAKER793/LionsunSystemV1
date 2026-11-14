package com.lionsun.auditoria.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "historial_cambio", schema = "dbo")
@Immutable
@Getter
@Setter
@NoArgsConstructor
public class HistorialCambio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "operacion_id", nullable = false, updatable = false)
    private Integer operacionId;

    @Column(name = "usuario_id", updatable = false)
    private Integer usuarioId;

    @Column(name = "cliente_id", updatable = false)
    private Integer clienteId;

    @Column(name = "venta_id", updatable = false)
    private Integer ventaId;

    @Column(name = "pago_id", updatable = false)
    private Integer pagoId;

    @Nationalized
    @Column(name = "antes_json", columnDefinition = "nvarchar(max)", updatable = false)
    private String antes;

    @Nationalized
    @Column(name = "despues_json", columnDefinition = "nvarchar(max)", updatable = false)
    private String despues;
}
