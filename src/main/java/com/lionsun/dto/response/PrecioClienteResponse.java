package com.lionsun.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Response de precio personalizado por cliente
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrecioClienteResponse {

    private Integer id;

    private Integer clienteId;

    private Integer productoId;

    private BigDecimal precio;
}