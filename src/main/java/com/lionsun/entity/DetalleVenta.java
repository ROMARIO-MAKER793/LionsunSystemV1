package com.lionsun.entity;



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
@Table(name = "DetalleVenta")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleVenta extends BaseEntity{
	
		@Column(name="cantidad",nullable = false)
	    private Integer cantidad;

		@Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
		private BigDecimal precioUnitario;

		@Column(nullable = false, precision = 12, scale = 2)
		private BigDecimal subtotal;

	    
	    //=========================
	   // RELACIONES
	   // =========================

	    @ManyToOne(fetch = FetchType.LAZY)
	    @JoinColumn(name = "venta_id", nullable = false)
	    private Venta venta;

	    @ManyToOne(fetch = FetchType.LAZY)
	    @JoinColumn(name = "producto_id", nullable = false)
	    private Producto producto;
	    
}
