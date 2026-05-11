package com.lionsun.dto.request;


import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.ProcesoProducto;
import com.lionsun.enums.TipoProducto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request para actualizar producto
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoUpdateRequest {

    private String nombre;

    private TipoProducto tipo;

    private CategoriaProducto categoria;

    private ProcesoProducto proceso;

    private BigDecimal precioBase;

    private Boolean activo;
}

