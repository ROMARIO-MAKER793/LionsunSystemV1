package com.lionsun.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Request para aplicar un pago a una venta
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AplicacionPagoCreateRequest {

    private BigDecimal montoAplicado;

    private Integer pagoId;

    private Integer ventaId;
}