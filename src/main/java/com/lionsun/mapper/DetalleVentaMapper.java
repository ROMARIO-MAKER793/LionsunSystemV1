package com.lionsun.mapper;

import org.springframework.stereotype.Component;
import com.lionsun.dto.request.DetalleVentaCreateRequest;
import com.lionsun.dto.request.DetalleVentaUpdateRequest;
import com.lionsun.dto.response.DetalleVentaResponse;
import com.lionsun.entity.DetalleVenta;

@Component
public class DetalleVentaMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public DetalleVenta toEntity(
            DetalleVentaCreateRequest request) {

        DetalleVenta detalleVenta = new DetalleVenta();

        detalleVenta.setCantidad(request.getCantidad());

        return detalleVenta;
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public DetalleVentaResponse toResponse(
            DetalleVenta detalleVenta) {

        DetalleVentaResponse response =
                new DetalleVentaResponse();

        response.setId(detalleVenta.getId());

        response.setCantidad(
                detalleVenta.getCantidad());

        response.setPrecioUnitario(
                detalleVenta.getPrecioUnitario());

        response.setSubtotal(
                detalleVenta.getSubtotal());

        response.setProductoId(
                detalleVenta.getProducto().getId());

        response.setVentaId(
                detalleVenta.getVenta().getId());

        return response;
    }
    
    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntityFromRequest(
            DetalleVentaUpdateRequest request,
            DetalleVenta detalleVenta) {

        detalleVenta.setCantidad(
                request.getCantidad());
    }

}