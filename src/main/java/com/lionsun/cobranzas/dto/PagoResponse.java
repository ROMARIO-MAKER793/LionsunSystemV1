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
 * Response de pago hacia frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagoResponse {

    private Integer id;

    private BigDecimal monto;

    private MetodoPago metodo;

    private String imagenUrl;

    private String codigoUnico;

    private LocalDateTime fechaPago;

    private Integer clienteId;
}
