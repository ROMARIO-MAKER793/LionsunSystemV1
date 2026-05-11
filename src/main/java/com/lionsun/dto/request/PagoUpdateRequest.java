package com.lionsun.dto.request;

import com.lionsun.enums.MetodoPago;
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
public class PagoUpdateRequest {

    private BigDecimal monto;

    private MetodoPago metodo;

    private String imagenUrl;

    private LocalDateTime fechaPago;
}