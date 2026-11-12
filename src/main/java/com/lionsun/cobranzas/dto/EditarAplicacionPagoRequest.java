package com.lionsun.cobranzas.dto;

import com.lionsun.cobranzas.entity.Pago;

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
public class EditarAplicacionPagoRequest {

    private BigDecimal montoAplicado;
}
