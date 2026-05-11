package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Request para asignar precio personalizado a un cliente
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrecioClienteCreateRequest {

    private Integer clienteId;

    private Integer productoId;

    private BigDecimal precio;
}
