package com.lionsun.dto.response;

import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.ProcesoProducto;
import com.lionsun.enums.TipoProducto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Response de producto hacia frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoResponse {

    private Integer id;

    private String codigo;

    private String nombre;

    private TipoProducto tipo;

    private CategoriaProducto categoria;

    private ProcesoProducto proceso;

    private BigDecimal precioBase;

    private Boolean activo;
}