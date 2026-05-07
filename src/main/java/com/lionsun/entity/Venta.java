package com.lionsun.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "Venta")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Venta extends BaseEntity {

    @Column(name = "numero_guia", nullable = false, unique = true, length = 20)
    private String numeroGuia;

    @Column(nullable = false)
    private Integer estado;

    @Column(name = "estado_pago", nullable = false)
    private Integer estadoPago;

    @Column(nullable = false)
    private Double total;

    @Column(name = "total_pagado")
    private Double totalPagado;

    @Column(name = "fecha_operacion", nullable = false)
    private LocalDateTime fechaOperacion;

    @Column(name = "editable_hasta")
    private LocalDateTime editableHasta;

  
    /*
    =========================
    RELACIONES
    =========================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @OneToMany(mappedBy = "venta")
    private List<DetalleVenta> detalles;

    @OneToMany(mappedBy = "venta")
    private List<AplicacionPago> aplicacionesPago;
    */
}
