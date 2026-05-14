package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.ClienteCreateRequest;
import com.lionsun.dto.request.ClienteUpdateRequest;
import com.lionsun.dto.response.ClienteResponse;
import com.lionsun.entity.Cliente;


@Component
public class ClienteMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Cliente toEntity(ClienteCreateRequest request) {

        return Cliente.builder()
                .nombre(request.getNombre())
                .documento(request.getDocumento())
                .telefono(request.getTelefono())
                .direccion(request.getDireccion())
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public ClienteResponse toResponse(Cliente cliente) {

        return ClienteResponse.builder()
                .id(cliente.getId())
                .nombre(cliente.getNombre())
                .documento(cliente.getDocumento())
                .telefono(cliente.getTelefono())
                .direccion(cliente.getDireccion())
                .activo(cliente.getActivo())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            ClienteUpdateRequest request,
            Cliente cliente) {

        cliente.setNombre(request.getNombre());
        cliente.setTelefono(request.getTelefono());
        cliente.setDireccion(request.getDireccion());
    }
}