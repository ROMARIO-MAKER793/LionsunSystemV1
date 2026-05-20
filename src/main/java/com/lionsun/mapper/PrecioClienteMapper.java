package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.PrecioClienteCreateRequest;
import com.lionsun.dto.request.PrecioClienteUpdateRequest;
import com.lionsun.dto.response.PrecioClienteResponse;
import com.lionsun.entity.PrecioCliente;

@Component
public class PrecioClienteMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public PrecioCliente toEntity(
            PrecioClienteCreateRequest request) {

        PrecioCliente precioCliente =
                new PrecioCliente();

        precioCliente.setPrecio(request.getPrecio());

        return precioCliente;
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY (parcial)
    ========================================
    */

    public void updateEntityFromRequest(
            PrecioClienteUpdateRequest request,
            PrecioCliente precioCliente) {

        precioCliente.setPrecio(request.getPrecio());
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public PrecioClienteResponse toResponse(
            PrecioCliente precioCliente) {

        PrecioClienteResponse response =
                new PrecioClienteResponse();

        response.setId(precioCliente.getId());

        response.setPrecio(precioCliente.getPrecio());

        response.setClienteId(
                precioCliente.getCliente().getId());

        response.setProductoId(
                precioCliente.getProducto().getId());

        return response;
    }
}