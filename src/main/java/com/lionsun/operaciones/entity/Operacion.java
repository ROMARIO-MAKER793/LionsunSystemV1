package com.lionsun.operaciones.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "operacion", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Operacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private Integer actorId;

    @Column(name = "tipo", nullable = false, length = 40, updatable = false)
    private String tipo;

    @Column(name = "clave_idempotencia", nullable = false, length = 100, updatable = false)
    private String clave;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "huella_comando", nullable = false, length = 32,
            columnDefinition = "binary(32)", updatable = false)
    private byte[] huella;

    @Nationalized
    @Column(name = "motivo", length = 1000, updatable = false)
    private String motivo;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "registrado_en", nullable = false, columnDefinition = "datetime2(6)", updatable = false)
    private Instant registradoEn;

    @Nationalized
    @Column(name = "recibo_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String recibo;
}
