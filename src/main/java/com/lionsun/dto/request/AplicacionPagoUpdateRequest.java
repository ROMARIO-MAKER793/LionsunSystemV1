package com.lionsun.dto.request;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para actualizar aplicación de pago
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AplicacionPagoUpdateRequest {

    private BigDecimal montoAplicado;
}
