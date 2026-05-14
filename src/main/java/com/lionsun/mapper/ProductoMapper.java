package com.lionsun.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.dto.request.ProductoCreateRequest;
import com.lionsun.dto.request.ProductoUpdateRequest;
import com.lionsun.dto.response.ProductoResponse;
import com.lionsun.entity.Producto;

@Component
public class ProductoMapper {

    /*
    ========================================
    CREATE REQUEST → ENTITY
    ========================================
    */

    public Producto toEntity(ProductoCreateRequest request) {

        return Producto.builder()
                .codigo(request.getCodigo())
                .nombre(request.getNombre())
                .tipo(request.getTipo())
                .categoria(request.getCategoria())
                .proceso(request.getProceso())
                .precioBase(request.getPrecioBase())
                .build();
    }

    /*
    ========================================
    ENTITY → RESPONSE DTO
    ========================================
    */

    public ProductoResponse toResponse(Producto producto) {

        return ProductoResponse.builder()
                .id(producto.getId())
                .codigo(producto.getCodigo())
                .nombre(producto.getNombre())
                .tipo(producto.getTipo())
                .categoria(producto.getCategoria())
                .proceso(producto.getProceso())
                .precioBase(producto.getPrecioBase())
                .activo(producto.getActivo())
                .build();
    }

    /*
    ========================================
    UPDATE REQUEST → ENTITY EXISTENTE
    ========================================
    */

    public void updateEntity(
            ProductoUpdateRequest request,
            Producto producto) {

        producto.setNombre(request.getNombre());
        producto.setTipo(request.getTipo());
        producto.setCategoria(request.getCategoria());
        producto.setProceso(request.getProceso());
        producto.setPrecioBase(request.getPrecioBase());
    }
}