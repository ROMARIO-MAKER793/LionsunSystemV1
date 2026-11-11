package com.lionsun.clientes.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cliente", schema = "dbo")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Cliente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized
    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Nationalized
    @Column(name = "documento", length = 20)
    private String documento;

    @Nationalized
    @Column(name = "telefono", length = 20)
    private String telefono;

    @Nationalized
    @Column(name = "direccion", length = 150)
    private String direccion;

    @Builder.Default
    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "creado_en", nullable = false, updatable = false, columnDefinition = "datetime2(6)")
    private Instant creadoEn;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "actualizado_en", columnDefinition = "datetime2(6)")
    private Instant actualizadoEn;
}
