package com.lionsun.entity;

import java.util.List;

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
	
	private String codigo;
	
	private String nombre;
	
	private String tipo;
	
	private String categoria;
	
	private String proceso;
	
	private Double precioBase;
	
	private Boolean activo = true;
	
	//Relaciones
	
	// Un producto puede estar en muchos detalles de venta
	/*
	 * @OneToMany(mappedBy = "producto", fetch= FetchType.LAZY) private
	 * List<DetalleVenta> detallesVenta;
	 * 
	 * // Un producto puede tener precios personalizados por cliente
	 * 
	 * @OneToMany(mappedBy = "producto", fetch = FetchType.LAZY) private
	 * List<PrecioCliente> preciosCliente;
	 */
	
	
}
