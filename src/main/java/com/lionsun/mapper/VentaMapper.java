package com.lionsun.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.request.VentaUpdateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.entity.Venta;

@Component
public class VentaMapper {

    private final DetalleVentaMapper detalleVentaMapper;

    VentaMapper(DetalleVentaMapper detalleVentaMapper) {
        this.detalleVentaMapper = detalleVentaMapper;
    }

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Venta toEntity(VentaCreateRequest request) {

        return Venta.builder()
        		.numeroGuia(request.getNumeroGuia())
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public VentaResponse toResponse(Venta venta) {

        return VentaResponse.builder()
                .id(venta.getId())
                .numeroGuia(venta.getNumeroGuia())
                .estado(venta.getEstado())
                .estadoPago(venta.getEstadoPago())
                .total(venta.getTotal())
                .totalPagado(venta.getTotalPagado())
                .fechaOperacion(venta.getFechaOperacion())
                .editableHasta(venta.getEditableHasta())
                .clienteId(venta.getCliente().getId())
                .usuarioId(venta.getUsuario().getId())
                .detalles(venta.getDetalles() == null? List.of():venta.getDetalles().stream().map(detalleVentaMapper::toResponse)
                .toList())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            VentaUpdateRequest request,
            Venta venta) {

        if (request.getNumeroGuia() != null) {
            venta.setNumeroGuia(request.getNumeroGuia());
        }

        if (request.getEstado() != null) {
            venta.setEstado(request.getEstado());
        }

        if (request.getEstadoPago() != null) {
            venta.setEstadoPago(request.getEstadoPago());
        }
    }
}