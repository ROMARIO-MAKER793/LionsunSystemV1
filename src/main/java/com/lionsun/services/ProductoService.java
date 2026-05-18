package com.lionsun.services;

import java.util.List;

import com.lionsun.dto.request.ProductoCreateRequest;
import com.lionsun.dto.request.ProductoUpdateRequest;
import com.lionsun.dto.response.ProductoResponse;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.TipoProducto;

public interface ProductoService {

    ProductoResponse registrarProducto(ProductoCreateRequest request);

    ProductoResponse actualizarProducto(Integer id, ProductoUpdateRequest request);

    ProductoResponse obtenerProductoPorId(Integer id);

    ProductoResponse obtenerProductoPorCodigo(String codigo);

    List<ProductoResponse> listarProductos();

    List<ProductoResponse> listarProductosActivos();

    List<ProductoResponse> buscarProductosPorNombre(String nombre);

    List<ProductoResponse> listarPorTipo(TipoProducto tipo);

    List<ProductoResponse> listarPorCategoria(CategoriaProducto categoria);

    void desactivarProducto(Integer id);

    void activarProducto(Integer id);
}