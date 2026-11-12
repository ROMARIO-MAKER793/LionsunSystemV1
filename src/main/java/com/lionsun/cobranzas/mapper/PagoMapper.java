package com.lionsun.cobranzas.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.cobranzas.dto.CrearPagoRequest;
import com.lionsun.cobranzas.dto.EditarPagoRequest;
import com.lionsun.cobranzas.dto.PagoResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.cobranzas.entity.Pago;

@Component
public class PagoMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Pago toEntity(
            CrearPagoRequest request,
            Cliente cliente) {

        return Pago.builder()
                .monto(request.getMonto())
                .metodo(request.getMetodo())
                .imagenUrl(request.getImagenUrl())
                .codigoUnico(request.getCodigoUnico())
                .fechaPago(request.getFechaPago())
                .cliente(cliente)
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public PagoResponse toResponse(
            Pago pago) {

        return PagoResponse.builder()
                .id(pago.getId())
                .monto(pago.getMonto())
                .metodo(pago.getMetodo())
                .imagenUrl(pago.getImagenUrl())
                .codigoUnico(pago.getCodigoUnico())
                .fechaPago(pago.getFechaPago())
                .clienteId(pago.getCliente().getId())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            EditarPagoRequest request,
            Pago pago) {

        pago.setMonto(request.getMonto());
        pago.setMetodo(request.getMetodo());
        pago.setImagenUrl(request.getImagenUrl());
        pago.setFechaPago(request.getFechaPago());
    }
}
