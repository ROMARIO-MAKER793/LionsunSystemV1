package com.lionsun.cobranzas.entity;

import com.lionsun.compartido.entity.BaseEntity;

import com.lionsun.identidad.entity.Usuario;

import com.lionsun.clientes.entity.Cliente;


import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.lionsun.cobranzas.entity.MetodoPago;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="Pago")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class
Pago extends BaseEntity {
	
		@Column(nullable = false, precision = 12, scale = 2)
		private BigDecimal monto;
	
		@Enumerated(EnumType.STRING)
		@Column(nullable = false, length = 20)
		private MetodoPago metodo;

	    @Column(name = "imagen_url", length = 255)
	    private String imagenUrl;

	    @Column(name = "codigo_unico", unique = true, length = 50)
	    private String codigoUnico;
	    
	    @Builder.Default
	    @Column(name = "fecha_pago", nullable = false)
	    private LocalDateTime fechaPago = LocalDateTime.now();

	    /*
	    ========================================
	    RELACIONES
	    ========================================
	    */

	    // Muchos pagos pertenecen a un cliente
	     @ManyToOne(fetch = FetchType.LAZY)
	     @JoinColumn(name = "cliente_id", nullable = false)
	     private Cliente cliente;

	    // Muchos pagos pueden ser registrados por un usuario
	    // (auditoría del sistema)
	     @ManyToOne(fetch = FetchType.LAZY)
	     @JoinColumn(name = "usuario_id", nullable = false)
	     private Usuario usuario;

	    // Un pago puede aplicarse a muchas ventas
	    // mediante AplicacionPago
	     @OneToMany(mappedBy = "pago")
	     private List<AplicacionPago> aplicacionesPago;

}
