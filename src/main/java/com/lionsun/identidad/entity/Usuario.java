package com.lionsun.identidad.entity;

import java.time.Instant;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import com.lionsun.identidad.entity.RolUsuario;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Version;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "usuario", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized @Column(name="nombre",nullable = false, length = 100)
    private String nombre;

    @Nationalized @Column(name="username",nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RolUsuario rol;

    @Builder.Default
    @Column(name="activo",nullable = false)
    private Boolean activo = true;

    @Version @Column(nullable = false)
    private Long version;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "creado_en", nullable = false, updatable = false, columnDefinition = "datetime2(6)")
    private Instant creadoEn;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "actualizado_en", columnDefinition = "datetime2(6)")
    private Instant actualizadoEn;

    @PrePersist
    void onCreate() { creadoEn = Instant.now(); }

    @PreUpdate
    void onUpdate() { actualizadoEn = Instant.now(); }
    

}
