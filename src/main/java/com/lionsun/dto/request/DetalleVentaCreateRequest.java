package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleVentaCreateRequest {
	
	private Integer cantidad;
	
	private Integer ProductoId;
	
	private Integer ventaId;
}
