package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Request para actualizar precio de cliente
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrecioClienteUpdateRequest {

    private BigDecimal precio;
}