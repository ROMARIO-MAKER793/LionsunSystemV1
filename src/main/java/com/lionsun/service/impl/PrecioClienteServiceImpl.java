package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lionsun.entity.PrecioCliente;
import com.lionsun.mapper.PrecioClienteMapper;
import com.lionsun.repository.ClienteRepository;
import com.lionsun.repository.PrecioClienteRepository;
import com.lionsun.repository.ProductoRepository;
import com.lionsun.services.PrecioClienteService;


import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class PrecioClienteServiceImpl implements PrecioClienteService {
	
	 	private final PrecioClienteRepository precioClienteRepository;
	    private final PrecioClienteMapper precioClienteMapper;
	    private final ClienteRepository clienteRepository;
	    private final ProductoRepository productoRepository;
	
	@Override
	public PrecioCliente asignarPrecioCliente(Integer clienteId, Integer productoId, BigDecimal precio) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public PrecioCliente actualizarPrecio(Integer Id, BigDecimal nuevoPrecio) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public PrecioCliente obtenerPorId(Integer id) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Optional<PrecioCliente> obtenerPorClienteYProducto(Integer clienteId, Integer productoId) {
		// TODO Auto-generated method stub
		return Optional.empty();
	}

	@Override
	public List<PrecioCliente> listarPorCliente(Integer clienteId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<PrecioCliente> listarPorProducto(Integer productoId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void eliminarPrecioCliente(Integer id) {
		// TODO Auto-generated method stub
		
	}

}
