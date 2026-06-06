package com.lionsun.dto.request;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para registrar una venta
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaCreateRequest {

    private Integer clienteId;

    private Integer usuarioId;
    
    private String numeroGuia;
    
    private List<DetalleVentaCreateRequest> detalles;
}