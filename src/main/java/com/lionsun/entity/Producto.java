package com.lionsun.entity;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.ProcesoProducto;
import com.lionsun.enums.TipoProducto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="Producto")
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
	
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TipoProducto tipo;
	
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CategoriaProducto categoria;
	
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProcesoProducto proceso;
	
	@Column( name ="precio_base",nullable = false, precision = 12, scale= 2)
	private BigDecimal precioBase;
	
	@Builder.Default
	@Column(nullable = false)
	private Boolean activo = true;
	
	//Relaciones
	
	// Un producto puede estar en muchos detalles de venta
	
	  @OneToMany(mappedBy = "producto", fetch= FetchType.LAZY)
	  private List<DetalleVenta> detallesVenta;
	  
	  // Un producto puede tener precios personalizados por cliente
	  
	  @OneToMany(mappedBy = "producto", fetch = FetchType.LAZY)
	  private List<PrecioCliente> preciosCliente;
	 
	
	
}
