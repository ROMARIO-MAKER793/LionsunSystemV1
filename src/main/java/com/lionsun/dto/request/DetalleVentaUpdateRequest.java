package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleVentaUpdateRequest {
	
	private Integer cantidad;
	
	private Integer productoId;
}
