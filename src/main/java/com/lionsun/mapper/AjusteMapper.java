package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.AjusteCreateRequest;
import com.lionsun.dto.request.AjusteUpdateRequest;
import com.lionsun.dto.response.AjusteResponse;
import com.lionsun.entity.Ajuste;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.entity.Venta;

@Component
public class AjusteMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Ajuste toEntity(
            AjusteCreateRequest request,
            Cliente cliente,
            Venta venta) {

        return Ajuste.builder()
                .monto(request.getMonto())
                .tipo(request.getTipo())
                .descripcion(request.getDescripcion())
                .cliente(cliente)
                .venta(venta)
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public AjusteResponse toResponse(
            Ajuste ajuste) {

        return AjusteResponse.builder()
                .id(ajuste.getId())
                .monto(ajuste.getMonto())
                .tipo(ajuste.getTipo())
                .descripcion(ajuste.getDescripcion())
                .clienteId(ajuste.getCliente().getId())
                .ventaId(ajuste.getVenta().getId())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            AjusteUpdateRequest request,
            Ajuste ajuste) {

        ajuste.setMonto(request.getMonto());
        ajuste.setTipo(request.getTipo());
        ajuste.setDescripcion(request.getDescripcion());
    }
}
