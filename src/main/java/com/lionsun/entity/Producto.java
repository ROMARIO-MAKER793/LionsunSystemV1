package com.lionsun.entity;

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="Producto", uniqueConstraints = {@UniqueConstraint(columnNames = {"tipo","categoria","proceso"})})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Producto extends BaseEntity {
	
	@Column(nullable = false, unique= true, length = 20)
	private String codigo;
	
	@Column(nullable = false, length = 100)
	private String nombre;
	
	@Column(nullable = false, length = 100)
	private String tipo;
	
	@Column(nullable = false, length = 100)
	private String categoria;
	
	@Column(nullable = false, length = 100)
	private String proceso;
	
	@Column(nullable = false, precision = 12, scale= 2)
	private BigDecimal precioBase;
	
	@Builder.Default
	
	private Boolean activo = true;
	
	//Relaciones
	
	// Un producto puede estar en muchos detalles de venta
	
	  @OneToMany(mappedBy = "producto", fetch= FetchType.LAZY) private
	  List<DetalleVenta> detallesVenta;
	  
	  // Un producto puede tener precios personalizados por cliente
	  
	  @OneToMany(mappedBy = "producto", fetch = FetchType.LAZY) private
	  List<PrecioCliente> preciosCliente;
	 
	
	
}
