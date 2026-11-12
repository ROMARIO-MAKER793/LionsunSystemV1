package com.lionsun.cobranzas.dto;

import com.lionsun.cobranzas.entity.Pago;

import com.lionsun.cobranzas.entity.MetodoPago;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request para actualizar pago
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EditarPagoRequest {

    private BigDecimal monto;

    private MetodoPago metodo;

    private String imagenUrl;

    private LocalDateTime fechaPago;
}