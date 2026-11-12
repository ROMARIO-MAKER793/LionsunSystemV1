package com.lionsun.cobranzas.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.cobranzas.dto.CrearAplicacionPagoRequest;
import com.lionsun.cobranzas.dto.EditarAplicacionPagoRequest;
import com.lionsun.cobranzas.dto.AplicacionPagoResponse;
import com.lionsun.cobranzas.entity.AplicacionPago;
import com.lionsun.cobranzas.entity.Pago;
import com.lionsun.guias.entity.Venta;

@Component
public class AplicacionPagoMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public AplicacionPago toEntity(
            CrearAplicacionPagoRequest request,
            Pago pago,
            Venta venta) {

        return AplicacionPago.builder()
                .montoAplicado(request.getMontoAplicado())
                .pago(pago)
                .venta(venta)
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public AplicacionPagoResponse toResponse(
            AplicacionPago aplicacionPago) {

        return AplicacionPagoResponse.builder()
                .id(aplicacionPago.getId())
                .montoAplicado(aplicacionPago.getMontoAplicado())
                .pagoId(aplicacionPago.getPago().getId())
                .ventaId(aplicacionPago.getVenta().getId())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            EditarAplicacionPagoRequest request,
            AplicacionPago aplicacionPago) {

        aplicacionPago.setMontoAplicado(
                request.getMontoAplicado());
    }
}