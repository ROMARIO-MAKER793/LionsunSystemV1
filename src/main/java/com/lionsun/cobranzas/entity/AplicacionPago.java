package com.lionsun.cobranzas.entity;

import com.lionsun.guias.entity.Venta;

import com.lionsun.compartido.entity.BaseEntity;

import java.math.BigDecimal;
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
@Table(name = "AplicacionPago")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AplicacionPago extends BaseEntity {

    @Column(name = "monto_aplicado", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoAplicado;
    
    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /*
    ========================================
    RELACIONES
    ========================================
    */

    // Muchas aplicaciones pertenecen a un pago
     @ManyToOne(fetch = FetchType.LAZY)
     @JoinColumn(name = "pago_id", nullable = false)
     private Pago pago;

    // Muchas aplicaciones pertenecen a una venta
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;
	

}
