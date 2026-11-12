package com.lionsun.cobranzas.dto;

import com.lionsun.cobranzas.entity.Pago;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Response de aplicación de pago
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AplicacionPagoResponse {

    private Integer id;

    private BigDecimal montoAplicado;

    private Integer pagoId;

    private Integer ventaId;
}
