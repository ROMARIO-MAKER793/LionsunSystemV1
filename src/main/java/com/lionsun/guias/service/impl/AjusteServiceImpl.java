package com.lionsun.guias.service.impl;

import com.lionsun.compartido.entity.BaseEntity;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lionsun.guias.dto.CrearAjusteRequest;
import com.lionsun.guias.dto.AjusteResponse;
import com.lionsun.guias.entity.Ajuste;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.guias.entity.Venta;
import com.lionsun.compartido.exception.ExcepcionNegocio;
import com.lionsun.clientes.exception.ClienteNoEncontradoException;
import com.lionsun.guias.exception.VentaNoEncontradaException;
import com.lionsun.guias.mapper.AjusteMapper;
import com.lionsun.guias.repository.AjusteRepository;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.guias.repository.VentaRepository;
import com.lionsun.guias.service.AjusteService;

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
	        CrearAjusteRequest request) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    Cliente cliente =
	            clienteRepository.findById(
	                    request.getClienteId())
	            .orElseThrow(() ->
	                    new ClienteNoEncontradoException(
	                            "Cliente no encontrado con ID: "
	                                    + request.getClienteId()));

	    Venta venta = null;

	    if (request.getVentaId() != null) {
	        venta = ventaRepository.findById(
	                        request.getVentaId())
	                .orElseThrow(() ->
	                        new VentaNoEncontradaException(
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
	        throw new ExcepcionNegocio(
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
	                    new ExcepcionNegocio(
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
	        throw new ClienteNoEncontradoException(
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
	        throw new VentaNoEncontradaException(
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
	        throw new ClienteNoEncontradoException(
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
	        throw new ExcepcionNegocio(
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
	                    new ExcepcionNegocio(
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
