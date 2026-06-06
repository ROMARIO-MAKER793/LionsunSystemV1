package com.lionsun.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;

/**
 * Response de venta hacia frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaResponse {

    private Integer id;

    private String numeroGuia;

    private EstadoVenta estado;

    private EstadoPago estadoPago;

    private BigDecimal total;

    private BigDecimal totalPagado;

    private LocalDateTime fechaOperacion;

    private LocalDateTime editableHasta;

    private Integer clienteId;

    private Integer usuarioId;
    
    private List<DetalleVentaResponse> detalles;
}
