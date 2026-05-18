package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.AplicacionPagoCreateRequest;
import com.lionsun.dto.request.AplicacionPagoUpdateRequest;
import com.lionsun.dto.response.AplicacionPagoResponse;
import com.lionsun.entity.AplicacionPago;
import com.lionsun.entity.Pago;
import com.lionsun.entity.Venta;

@Component
public class AplicacionPagoMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public AplicacionPago toEntity(
            AplicacionPagoCreateRequest request,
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
            AplicacionPagoUpdateRequest request,
            AplicacionPago aplicacionPago) {

        aplicacionPago.setMontoAplicado(
                request.getMontoAplicado());
    }
}