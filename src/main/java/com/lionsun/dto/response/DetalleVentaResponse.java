package com.lionsun.dto.response;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleVentaResponse {
	
	private Integer id;
	
	private Integer cantidad;
	
	private BigDecimal precioUnitario;
	
	private BigDecimal subtotal;
	
	private Integer productoId;
	
	private Integer ventaId;

}
