package com.lionsun.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lionsun.dto.response.ProductoResponse;
import com.lionsun.entity.Producto;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.TipoProducto;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.ProductoNotFoundException;
import com.lionsun.mapper.ProductoMapper;
import com.lionsun.repository.ProductoRepository;
import com.lionsun.services.ProductoService;

import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {
	
	private final ProductoRepository productoRepository;
	
	private final ProductoMapper productoMapper;

	
	@Override
	@Transactional(readOnly = true)
	public ProductoResponse obtenerProductoPorId(Integer id) {

	    /*
	    ========================================
	    BÚSQUEDA DEL PRODUCTO
	    ========================================
	    */

	    Producto producto = productoRepository
	            .findById(id)
	            .orElseThrow(() ->
	                    new ProductoNotFoundException(
	                            "Producto no encontrado con id: " + id
	                    ));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return productoMapper.toResponse(producto);

	}

	@Override
	public ProductoResponse obtenerProductoPorCodigo(String codigo) {

	    /*
	    ========================================
	    VALIDACIÓN / CONSULTA
	    ========================================
	    */

	    Producto producto = productoRepository.findByCodigo(codigo)
	            .orElseThrow(() ->
	                    new ProductoNotFoundException("Producto no encontrado con código: " + codigo));

	    /*
	    ========================================
	    RETORNO
	    ========================================
	    */


	    return productoMapper.toResponse(producto);
	}

	@Override
	public List<ProductoResponse> listarProductos() {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Producto> productos = productoRepository.findAll();

	    /*
	    ========================================
	    VALIDACIÓN (opcional)
	    ========================================
	    */

	    if (productos.isEmpty()) {
	        throw new BusinessException("No existen productos registrados");
	    }

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    List<ProductoResponse> response =
	            productos.stream()
	                    .map(productoMapper::toResponse)
	                    .toList();

	    /*
	    ========================================
	    RETORNO
	    ========================================
	    */

	    return response;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoResponse> listarProductosActivos() {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Producto> productos =
	            productoRepository.findByActivoTrue();

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (productos.isEmpty()) {
	        throw new BusinessException(
	                "No existen productos activos"
	        );
	    }

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    List<ProductoResponse> response =
	            productos.stream()
	                    .map(productoMapper::toResponse)
	                    .toList();

	    /*
	    ========================================
	    RETORNO
	    ========================================
	    */

	    return response;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoResponse> buscarProductosPorNombre(String nombre) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (nombre == null || nombre.trim().isEmpty()) {
	        throw new BusinessException(
	                "El nombre del producto no puede estar vacío"
	        );
	    }

	    /*
	    ========================================
	    BÚSQUEDA
	    ========================================
	    */

	    List<Producto> productos =
	            productoRepository.findByNombreContainingIgnoreCase(nombre);

	    /*
	    ========================================
	    VALIDAR RESULTADO
	    ========================================
	    */

	    if (productos.isEmpty()) {
	        throw new ProductoNotFoundException(
	                "No se encontraron productos con el nombre: " + nombre
	        );
	    }

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return productos.stream()
	            .map(productoMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoResponse> listarPorTipo(TipoProducto tipo) {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Producto> productos =
	            productoRepository.findByTipo(tipo);

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (productos.isEmpty()) {
	        throw new BusinessException(
	                "No existen productos para el tipo: " + tipo
	        );
	    }

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    List<ProductoResponse> response =
	            productos.stream()
	                    .map(productoMapper::toResponse)
	                    .toList();

	    /*
	    ========================================
	    RETORNO
	    ========================================
	    */

	    return response;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductoResponse> listarPorCategoria(CategoriaProducto categoria) {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Producto> productos =
	            productoRepository.findByCategoria(categoria);

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (productos.isEmpty()) {
	        throw new BusinessException(
	                "No existen productos para la categoría: " + categoria
	        );
	    }

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    List<ProductoResponse> response =
	            productos.stream()
	                    .map(productoMapper::toResponse)
	                    .toList();

	    /*
	    ========================================
	    RETORNO
	    ========================================
	    */

	    return response;
	}


	
	

}
