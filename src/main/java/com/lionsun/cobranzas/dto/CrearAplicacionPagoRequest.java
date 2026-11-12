package com.lionsun.cobranzas.dto;

import com.lionsun.guias.entity.Venta;

import com.lionsun.cobranzas.entity.Pago;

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
public class CrearAplicacionPagoRequest {

    private BigDecimal montoAplicado;

    private Integer pagoId;

    private Integer ventaId;
}