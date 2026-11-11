package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lionsun.dto.request.AjusteCreateRequest;
import com.lionsun.dto.response.AjusteResponse;
import com.lionsun.entity.Ajuste;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.entity.Venta;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.ClienteNotFoundException;
import com.lionsun.exception.VentaNotFoundException;
import com.lionsun.mapper.AjusteMapper;
import com.lionsun.repository.AjusteRepository;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.repository.VentaRepository;
import com.lionsun.services.AjusteService;

import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class AjusteServiceImpl implements AjusteService {
	
	
	  	private final AjusteRepository ajusteRepository;

	    private final ClienteRepository clienteRepository;

	    private final VentaRepository ventaRepository;

	    private final AjusteMapper ajusteMapper;
	    
	@Override
	@Transactional
	public AjusteResponse registrarAjuste(
	        AjusteCreateRequest request) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    Cliente cliente =
	            clienteRepository.findById(
	                    request.getClienteId())
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con ID: "
	                                    + request.getClienteId()));

	    Venta venta = null;

	    if (request.getVentaId() != null) {
	        venta = ventaRepository.findById(
	                        request.getVentaId())
	                .orElseThrow(() ->
	                        new VentaNotFoundException(
	                                "Venta no encontrada con ID: "
	                                        + request.getVentaId()));
	    }

	    /*
	    ========================================
	    MAPEO DTO → ENTITY
	    ========================================
	    */

	    Ajuste ajuste =
	            ajusteMapper.toEntity(
	                    request,
	                    cliente,
	                    venta);

	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    Ajuste ajusteGuardado =
	            ajusteRepository.save(ajuste);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return ajusteMapper.toResponse(
	            ajusteGuardado);
	}
	
	@Override
	@Transactional(readOnly = true)
	public AjusteResponse obtenerPorId(Integer id) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (id == null) {
	        throw new BusinessException(
	                "El id es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    Ajuste ajuste =
	            ajusteRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Ajuste no encontrado con ID: " + id));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return ajusteMapper.toResponse(ajuste);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AjusteResponse> listarAjustes() {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Ajuste> ajustes =
	            ajusteRepository.findAll();

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return ajustes.stream()
	            .map(ajusteMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<AjusteResponse> listarPorCliente(Integer clienteId) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (clienteId == null) {
	        throw new ClienteNotFoundException(
	                "El clienteId es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Ajuste> ajustes =
	            ajusteRepository.findByClienteId(clienteId);

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return ajustes.stream()
	            .map(ajusteMapper::toResponse)
	            .toList();
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<AjusteResponse> listarPorVenta(Integer ventaId) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (ventaId == null) {
	        throw new VentaNotFoundException(
	                "El ventaId es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Ajuste> ajustes =
	            ajusteRepository.findByVentaId(ventaId);

	    /*
	    ========================================
	    MAPEO ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return ajustes.stream()
	            .map(ajusteMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public BigDecimal obtenerTotalAjustesPorCliente(Integer clienteId) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (clienteId == null) {
	        throw new ClienteNotFoundException(
	                "El clienteId es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    BigDecimal total =
	            ajusteRepository
	                    .sumMontoByClienteId(clienteId);

	    /*
	    ========================================
	    RESULTADO
	    ========================================
	    */

	    return total != null
	            ? total
	            : BigDecimal.ZERO;
	}

	@Override
	@Transactional
	public void eliminarAjuste(Integer id) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (id == null) {
	        throw new BusinessException(
	                "El id es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    Ajuste ajuste =
	            ajusteRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Ajuste no encontrado con ID: " + id));

	    /*
	    ========================================
	    ELIMINACIÓN (SOFT DELETE RECOMENDADO)
	    ========================================
	    */

	    // Recomendado si tienes BaseEntity con estado activo
	    ajuste.setActivo(false);

	    ajusteRepository.save(ajuste);
	}

}
