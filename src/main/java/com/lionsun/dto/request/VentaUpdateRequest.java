package com.lionsun.dto.request;

import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para actualizar venta
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaUpdateRequest {

    private EstadoVenta estado;

    private EstadoPago estadoPago;
}
