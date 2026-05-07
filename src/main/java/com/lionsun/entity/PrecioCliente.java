package com.lionsun.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;




@Entity
@Table(name = "PrecioCliente", uniqueConstraints = {@UniqueConstraint( columnNames = {"cliente_id", "producto_id"} )})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrecioCliente extends BaseEntity {

    @Column(name="precio",nullable = false)
    private Double precio;

    /*
    =========================
    RELACIONES
    =========================
    */

    /*
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;
    */

    /*
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;
    */
}
