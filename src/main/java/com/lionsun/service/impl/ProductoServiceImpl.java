package com.lionsun.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.lionsun.dto.request.ProductoCreateRequest;
import com.lionsun.dto.request.ProductoUpdateRequest;
import com.lionsun.dto.response.ProductoResponse;
import com.lionsun.entity.Producto;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.TipoProducto;
import com.lionsun.exception.BusinessException;
import com.lionsun.mapper.ProductoMapper;
import com.lionsun.repository.ProductoRepository;
import com.lionsun.services.ProductoService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {
	
	private final ProductoRepository productoRepository;
	
	private final ProductoMapper productoMapper;

	@Override
	public ProductoResponse registrarProducto(ProductoCreateRequest request) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    boolean existe = productoRepository.existsByCodigo(request.getCodigo());

	    if (existe) {
	        throw new BusinessException("Ya existe un producto con ese código");
	    }

	    /*
	    ========================================
	    MAPEO DTO → ENTITY
	    ========================================
	    */

	    Producto producto = productoMapper.toEntity(request);

	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    Producto productoGuardado = productoRepository.save(producto);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return productoMapper.toResponse(productoGuardado);
	}

	@Override
	public ProductoResponse actualizarProducto(Integer id, ProductoUpdateRequest request) {

	    /*
	    ========================================
	    VALIDACIÓN - EXISTENCIA
	    ========================================
	    */

	    Producto producto = productoRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException("Producto no encontrado con ID: " + id));

	    /*
	    ========================================
	    ACTUALIZACIÓN DE CAMPOS
	    ========================================
	    */

	    producto.setNombre(request.getNombre());
	    producto.setTipo(request.getTipo());
	    producto.setCategoria(request.getCategoria());
	    producto.setProceso(request.getProceso());
	    producto.setPrecioBase(request.getPrecioBase());

	    // SOLO si viene en el DTO (como en ClienteService)
	    producto.setActivo(request.getActivo());

	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    Producto productoActualizado = productoRepository.save(producto);

	    /*
	    ========================================
	    RESPONSE DTO
	    ========================================
	    */

	    return productoMapper.toResponse(productoActualizado);
	}

	@Override
	public ProductoResponse obtenerProductoPorId(Integer id) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public ProductoResponse obtenerProductoPorCodigo(String codigo) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<ProductoResponse> listarProductos() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<ProductoResponse> listarProductosActivos() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<ProductoResponse> buscarProductosPorNombre(String nombre) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<ProductoResponse> listarPorTipo(TipoProducto tipo) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<ProductoResponse> listarPorCategoria(CategoriaProducto categoria) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void desactivarProducto(Integer id) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void activarProducto(Integer id) {
		// TODO Auto-generated method stub
		
	}
	
	

}
