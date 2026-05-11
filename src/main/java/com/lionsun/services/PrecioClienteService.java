package com.lionsun.services;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.lionsun.entity.PrecioCliente;

public interface PrecioClienteService {
	
	PrecioCliente asignarPrecioCliente(Integer clienteId, Integer productoId, BigDecimal precio);
	
	PrecioCliente actualizarPrecio(Integer Id, BigDecimal nuevoPrecio);
	
	PrecioCliente obtenerPorId(Integer id);
	
	Optional<PrecioCliente> obtenerPorClienteYProducto(Integer clienteId , Integer productoId);
	
	List<PrecioCliente> listarPorCliente(Integer clienteId);
	
	List<PrecioCliente> listarPorProducto(Integer productoId);
	
	void eliminarPrecioCliente(Integer id);
	
	
}
