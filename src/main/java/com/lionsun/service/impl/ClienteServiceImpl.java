package com.lionsun.service.impl;

import java.util.List;
import org.springframework.stereotype.Service;
import com.lionsun.dto.request.ClienteCreateRequest;
import com.lionsun.dto.request.ClienteUpdateRequest;
import com.lionsun.dto.response.ClienteResponse;
import com.lionsun.entity.Cliente;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.ClienteNotFoundException;
import com.lionsun.mapper.ClienteMapper;
import com.lionsun.repository.ClienteRepository;
import com.lionsun.services.ClienteService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;


@Service
@Transactional
@RequiredArgsConstructor
public class ClienteServiceImpl implements ClienteService  {
	
	private final ClienteRepository clienteRepository;
	
	private final ClienteMapper clienteMapper;
	
	
	//metodo para evitar el boilerplate(codigo repetitivo)
	private void validarDocumentoDuplicado(String documento) {
		
		boolean existe = clienteRepository.existsByDocumento(documento);
		
		if(existe) {
			throw new ClienteNotFoundException("Ya existe un cliente con ese documento");
		}
	}


	@Override
	public ClienteResponse registrarCliente(ClienteCreateRequest request) {
		
		 /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    validarDocumentoDuplicado(request.getDocumento());

	    /*
	    ========================================
	    MAPEO DTO → ENTITY
	    ========================================
	    */

	    Cliente cliente = clienteMapper.toEntity(request);

	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    Cliente clienteGuardado =
	            clienteRepository.save(cliente);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return clienteMapper.toResponse(clienteGuardado);
		
	}


	@Override
	public ClienteResponse actualizarCliente(Integer id, ClienteUpdateRequest request) {
		
		 /*
	    ========================================
	    1. VALIDACIÓN - EXISTE CLIENTE
	    ========================================
	    */

	    Cliente cliente = clienteRepository.findById(id)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con id: " + id
	                    )
	            );

	    /*
	    ========================================
	    2. ACTUALIZACIÓN DE CAMPOS
	    ========================================
	    */

	    cliente.setNombre(request.getNombre());
	    cliente.setDocumento(request.getDocumento());
	    cliente.setTelefono(request.getTelefono());
	    cliente.setDireccion(request.getDireccion());
	    cliente.setActivo(request.getActivo());

	    /*
	    ========================================
	    3. PERSISTENCIA
	    ========================================
	    */

	    Cliente clienteActualizado = clienteRepository.save(cliente);

	    /*
	    ========================================
	    4. RESPONSE DTO
	    ========================================
	    */

	    return clienteMapper.toResponse(clienteActualizado);
	}


	@Override
	public ClienteResponse obtenerClientePorId(Integer id) {
		   /*
	    ========================================
	    1. BÚSQUEDA EN BASE DE DATOS
	    ========================================
	    */

	    Cliente cliente = clienteRepository.findById(id)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con id: " + id
	                    )
	            );

	    /*
	    ========================================
	    2. MAPPING ENTITY → RESPONSE
	    ========================================
	    */

	    return clienteMapper.toResponse(cliente);
	}


	@Override
	public ClienteResponse obtenerClientePorDocumento(String documento) {
		
		/*
	    ========================================
	    1. VALIDACIÓN + BÚSQUEDA
	    ========================================
	    */

	    Cliente cliente = clienteRepository.findByDocumento(documento)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con documento: " + documento
	                    )
	            );

	    /*
	    ========================================
	    2. MAPPING ENTITY → RESPONSE
	    ========================================
	    */

	    return clienteMapper.toResponse(cliente);
	}


	@Override
	public List<ClienteResponse> listarClientes() {
		
		/*
	    ========================================
	    1. OBTENER TODOS LOS CLIENTES
	    ========================================
	    */

	    List<Cliente> clientes = clienteRepository.findAll();

	    /*
	    ========================================
	    2. FILTRAR ACTIVOS + MAPEAR
	    ========================================
	    */

	    return clientes.stream()
	            .filter(Cliente::getActivo) // solo activos
	            .map(clienteMapper::toResponse)
	            .toList();
	}


	@Override
	public List<ClienteResponse> listarClientesActivos() {
		
		/*
	    ========================================
	    1. CONSULTA OPTIMIZADA EN BD
	    ========================================
	    */

	    List<Cliente> clientesActivos = clienteRepository.findByActivoTrue();

	    /*
	    ========================================
	    2. MAPPING ENTITY → RESPONSE
	    ========================================
	    */

	    return clientesActivos.stream()
	            .map(clienteMapper::toResponse)
	            .toList();
	}


	@Override
	public List<ClienteResponse> buscarClientesPorNombre(String nombre) {
		
		  /*
	    ========================================
	    1. CONSULTA EN BASE DE DATOS
	    ========================================
	    */

	    List<Cliente> clientes = clienteRepository
	            .findByNombreContainingIgnoreCase(nombre);

	    /*
	    ========================================
	    2. MAPPING ENTITY → RESPONSE
	    ========================================
	    */

	    return clientes.stream()
	            .map(clienteMapper::toResponse)
	            .toList();
	}


	@Override
	public void desactivarCliente(Integer id) {
		

	    /*
	    ========================================
	    1. BUSCAR CLIENTE
	    ========================================
	    */

	    Cliente cliente = clienteRepository.findById(id)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con id: " + id
	                    )
	            );

	    /*
	    ========================================
	    2. CAMBIO DE ESTADO (SOFT DELETE)
	    ========================================
	    */

	    cliente.setActivo(false);

	    /*
	    ========================================
	    3. PERSISTENCIA
	    ========================================
	    */

	    clienteRepository.save(cliente);
		
	}


	@Override
	public void activarCliente(Integer id) {
		
		   /*
	    ========================================
	    1. BUSCAR CLIENTE
	    ========================================
	    */

	    Cliente cliente = clienteRepository.findById(id)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con id: " + id
	                    )
	            );

	    /*
	    ========================================
	    2. CAMBIO DE ESTADO
	    ========================================
	    */

	    cliente.setActivo(true);

	    /*
	    ========================================
	    3. PERSISTENCIA
	    ========================================
	    */

	    clienteRepository.save(cliente);
		
	}




}
