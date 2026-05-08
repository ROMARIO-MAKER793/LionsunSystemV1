package com.lionsun.entity;

import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="Cliente")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class Cliente extends BaseEntity {
	

	@Column(length = 20)
	private String documento;
	
	@Column(nullable = false ,length = 100)
	private String nombre;
	
	@Column(length = 20)
	private String telefono;
	
	@Column(length = 150)
	private String direccion;
	
	@Builder.Default
	@Column(nullable = false)
	private Boolean activo = true;
	
	
	// RELACIONES

	
	  // Un cliente tiene muchas ventas
	  
	  @OneToMany(mappedBy = "cliente", fetch = FetchType.LAZY) 
	  private List<Venta> ventas;
	  
	  // Un cliente tiene muchos pagos
	  
	  @OneToMany(mappedBy = "cliente", fetch = FetchType.LAZY) 
	  private List<Pago>  pagos;
	  
	  // Un cliente tiene precios personalizados por producto
	  
	  @OneToMany(mappedBy = "cliente", fetch = FetchType.LAZY) 
	  private List<PrecioCliente> precios;
	  
	  // Un cliente puede tener ajustes (devoluciones, descuentos)
	  
	  @OneToMany(mappedBy = "cliente", fetch = FetchType.LAZY) 
	  private List<Ajuste> ajustes;
	 
}
