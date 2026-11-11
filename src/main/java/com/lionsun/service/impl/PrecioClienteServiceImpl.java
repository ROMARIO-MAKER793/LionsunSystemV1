package com.lionsun.service.impl;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.PrecioClienteCreateRequest;
import com.lionsun.dto.request.PrecioClienteUpdateRequest;
import com.lionsun.dto.response.PrecioClienteResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.entity.PrecioCliente;
import com.lionsun.entity.Producto;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.ClienteNotFoundException;
import com.lionsun.exception.ProductoNotFoundException;
import com.lionsun.mapper.PrecioClienteMapper;
import com.lionsun.clientes.repository.ClienteRepository;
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
	    public PrecioClienteResponse asignarPrecioCliente(
	            PrecioClienteCreateRequest request) {

	        /*
	        ========================================
	        VALIDAR CLIENTES
	        ========================================
	        */

	        Cliente cliente = clienteRepository.findById(
	                request.getClienteId())
	                .orElseThrow(() ->
	                        new ClienteNotFoundException(
	                                "Cliente no encontrado"));

	        /*
	        ========================================
	        VALIDAR PRODUCTO
	        ========================================
	        */

	        Producto producto = productoRepository.findById(
	                request.getProductoId())
	                .orElseThrow(() ->
	                        new ProductoNotFoundException(
	                                "Producto no encontrado"));

	        /*
	        ========================================
	        VALIDAR DUPLICADO
	        ========================================
	        */

	        boolean existe = precioClienteRepository
	                .existsByClienteIdAndProductoId(
	                        request.getClienteId(),
	                        request.getProductoId());

	        if (existe) {
	            throw new BusinessException(
	                    "Ya existe un precio asignado para este cliente y producto");
	        }

	        /*
	        ========================================
	        MAPEO DTO → ENTITY
	        ========================================
	        */

	        PrecioCliente precioCliente =
	                precioClienteMapper.toEntity(request);

	        /*
	        ========================================
	        ASIGNAR RELACIONES
	        ========================================
	        */

	        precioCliente.setCliente(cliente);

	        precioCliente.setProducto(producto);

	        /*
	        ========================================
	        PERSISTENCIA
	        ========================================
	        */

	        PrecioCliente precioGuardado =
	                precioClienteRepository.save(precioCliente);

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return precioClienteMapper.toResponse(
	                precioGuardado);
	    }
	    
	    
	    @Override
	    public PrecioClienteResponse actualizarPrecio(
	            Integer id,
	            PrecioClienteUpdateRequest request) {

	        /*
	        ========================================
	        VALIDAR EXISTENCIA
	        ========================================
	        */

	        PrecioCliente precioCliente = precioClienteRepository
	                .findById(id)
	                .orElseThrow(() ->
	                        new BusinessException(
	                                "Precio cliente no encontrado"));

	        /*
	        ========================================
	        ACTUALIZAR CAMPOS
	        ========================================
	        */

	        precioCliente.setPrecio(
	                request.getPrecio());

	        /*
	        ========================================
	        PERSISTENCIA
	        ========================================
	        */

	        PrecioCliente precioActualizado =
	                precioClienteRepository.save(
	                        precioCliente);

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return precioClienteMapper.toResponse(
	                precioActualizado);
	    }
		
	    @Override
	    @Transactional(readOnly = true)
	    public PrecioClienteResponse obtenerPorId(
	            Integer id) {

	        /*
	        ========================================
	        BÚSQUEDA
	        ========================================
	        */

	        PrecioCliente precioCliente = precioClienteRepository
	                .findById(id)
	                .orElseThrow(() ->
	                        new BusinessException(
	                                "Precio cliente no encontrado"));

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return precioClienteMapper.toResponse(
	                precioCliente);
	    }
		
	    @Override
	    @Transactional(readOnly = true)
	    public Optional<PrecioClienteResponse>
	    obtenerPorClienteIdAndProductoId(
	            Integer clienteId,
	            Integer productoId) {

	        /*
	        ========================================
	        BÚSQUEDA
	        ========================================
	        */

	        Optional<PrecioCliente> precioClienteOpt =
	                precioClienteRepository
	                        .findByClienteIdAndProductoId(
	                                clienteId,
	                                productoId);

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return precioClienteOpt
	                .map(precioClienteMapper::toResponse);
	    }
	    
	    @Override
	    @Transactional(readOnly = true)
	    public List<PrecioClienteResponse> listarPorCliente(
	            Integer clienteId) {

	        /*
	        ========================================
	        CONSULTA
	        ========================================
	        */

	        List<PrecioCliente> preciosCliente =
	                precioClienteRepository
	                        .findByClienteId(clienteId);

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return preciosCliente.stream()
	                .map(precioClienteMapper::toResponse)
	                .toList();
	    }
		
	    @Override
	    @Transactional(readOnly = true)
	    public List<PrecioClienteResponse> listarPorProducto(
	            Integer productoId) {

	        /*
	        ========================================
	        CONSULTA
	        ========================================
	        */

	        List<PrecioCliente> preciosProducto =
	                precioClienteRepository
	                        .findByProductoId(productoId);

	        /*
	        ========================================
	        ENTITY → RESPONSE DTO
	        ========================================
	        */

	        return preciosProducto.stream()
	                .map(precioClienteMapper::toResponse)
	                .toList();
	    }
		
	    @Override
	    public void eliminarPrecioCliente(
	            Integer id) {

	        /*
	        ========================================
	        VALIDAR EXISTENCIA
	        ========================================
	        */

	        PrecioCliente precioCliente =
	                precioClienteRepository
	                        .findById(id)
	                        .orElseThrow(() ->
	                                new BusinessException(
	                                        "Precio cliente no encontrado"));

	        /*
	        ========================================
	        ELIMINACIÓN LÓGICA
	        ========================================
	        */

	        precioCliente.setActivo(false);

	        /*
	        ========================================
	        PERSISTENCIA
	        ========================================
	        */

	        precioClienteRepository.save(precioCliente);
	    }
	
	

}
