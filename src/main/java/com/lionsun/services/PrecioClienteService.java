package com.lionsun.services;


import java.util.List;
import java.util.Optional;
import com.lionsun.dto.request.PrecioClienteCreateRequest;
import com.lionsun.dto.request.PrecioClienteUpdateRequest;
import com.lionsun.dto.response.PrecioClienteResponse;


public interface PrecioClienteService {
	
		PrecioClienteResponse asignarPrecioCliente(
	            PrecioClienteCreateRequest request);

	    /*
	    ========================================
	    ACTUALIZACIÓN
	    ========================================
	    */

	    PrecioClienteResponse actualizarPrecio(
	            Integer id,
	            PrecioClienteUpdateRequest request);

	    /*
	    ========================================
	    CONSULTAS
	    ========================================
	    */

	    PrecioClienteResponse obtenerPorId(
	            Integer id);

	    Optional<PrecioClienteResponse> obtenerPorClienteIdAndProductoId(
	            Integer clienteId,
	            Integer productoId);

	    List<PrecioClienteResponse> listarPorCliente(
	            Integer clienteId);

	    List<PrecioClienteResponse> listarPorProducto(
	            Integer productoId);

	    /*
	    ========================================
	    ELIMINACIÓN LÓGICA
	    ========================================
	    */

	    void eliminarPrecioCliente(
	            Integer id);

	
	
}
