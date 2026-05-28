package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.PagoCreateRequest;
import com.lionsun.dto.request.PagoUpdateRequest;
import com.lionsun.dto.response.PagoResponse;
import com.lionsun.entity.Cliente;
import com.lionsun.entity.Pago;
import com.lionsun.exception.BusinessException;
import com.lionsun.mapper.PagoMapper;
import com.lionsun.repository.ClienteRepository;
import com.lionsun.repository.PagoRepository;

import com.lionsun.services.PagoService;


import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class PagoServiceImpl implements PagoService {
	
	private final PagoRepository pagoRepository;

	private final PagoMapper pagoMapper;

	private final ClienteRepository clienteRepository;
	

	@Override
	@Transactional
	public PagoResponse registrarPago( PagoCreateRequest request) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    boolean existeCodigo =
	            pagoRepository
	                    .existsByCodigoUnico(
	                            request.getCodigoUnico());

	    if (existeCodigo) {
	        throw new BusinessException(
	                "Ya existe un pago con ese código único");
	    }

	    Cliente cliente =
	            clienteRepository.findById(
	                    request.getClienteId())
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Cliente no encontrado con ID: "
	                                    + request.getClienteId()));

	    /*
	    ========================================
	    MAPEO DTO → ENTITY
	    ========================================
	    */

	    Pago pago = pagoMapper.toEntity(request, cliente);


	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    Pago pagoGuardado =
	            pagoRepository.save(pago);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagoMapper.toResponse(
	            pagoGuardado);
	}
	@Override
	public PagoResponse actualizarPago(Integer id, PagoUpdateRequest request) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	@Transactional(readOnly = true)
	public PagoResponse obtenerPagoPorId(
	        Integer id) {

	    /*
	    ========================================
	    VALIDACIÓN Y CONSULTA
	    ========================================
	    */

	    Pago pago =
	            pagoRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Pago no encontrado con ID: "
	                                    + id));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagoMapper.toResponse(pago);
	}

	@Override
	@Transactional(readOnly = true)
	public PagoResponse obtenerPagoPorCodigoUnico(
	        String codigoUnico) {

	    /*
	    ========================================
	    VALIDACIÓN Y CONSULTA
	    ========================================
	    */

	    Pago pago =
	            pagoRepository
	                    .findByCodigoUnico(codigoUnico)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Pago no encontrado con código único: "
	                                    + codigoUnico));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagoMapper.toResponse(
	            pago);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PagoResponse> listarPagos() {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Pago> pagos =
	            pagoRepository.findAll();

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagos.stream()
	            .map(pagoMapper::toResponse)
	            .toList();
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<PagoResponse> listarPagosPorCliente(
	        Integer clienteId) {

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Pago> pagos =
	            pagoRepository
	                    .findByClienteId(clienteId);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagos.stream()
	            .map(pagoMapper::toResponse)
	            .toList();
	}
	
	

	@Override
	@Transactional(readOnly = true)
	public List<PagoResponse> listarPagosPorFecha(
	        LocalDate fechaInicio,
	        LocalDate fechaFin) {

	    /*
	    ========================================
	    VALIDACIÓN (RANGO FECHAS)
	    ========================================
	    */

	    if (fechaInicio == null || fechaFin == null) {
	        throw new BusinessException(
	                "Las fechas de inicio y fin son obligatorias");
	    }

	    if (fechaInicio.isAfter(fechaFin)) {
	        throw new BusinessException(
	                "La fecha inicio no puede ser mayor a la fecha fin");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<Pago> pagos =
	            pagoRepository
	                    .findByFechaPagoBetween(
	                            fechaInicio.atStartOfDay(),
	                            fechaFin.atTime(23, 59, 59));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return pagos.stream()
	            .map(pagoMapper::toResponse)
	            .toList();
	}	

	@Override
	@Transactional(readOnly = true)
	public BigDecimal obtenerTotalPagadoCliente(
	        Integer clienteId) {

	    /*
	    ========================================
	    VALIDACIÓN
	    ========================================
	    */

	    if (clienteId == null) {
	        throw new BusinessException(
	                "El clienteId es obligatorio");
	    }

	    /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    BigDecimal total =
	            pagoRepository
	                    .sumMontoByClienteId(clienteId);

	    return total != null
	            ? total
	            : BigDecimal.ZERO;
	}

}
