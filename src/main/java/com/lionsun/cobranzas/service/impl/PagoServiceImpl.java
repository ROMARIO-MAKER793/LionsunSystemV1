package com.lionsun.cobranzas.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.cobranzas.dto.CrearPagoRequest;
import com.lionsun.cobranzas.dto.EditarPagoRequest;
import com.lionsun.cobranzas.dto.PagoResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.cobranzas.entity.Pago;
import com.lionsun.compartido.exception.ExcepcionNegocio;
import com.lionsun.clientes.exception.ClienteNoEncontradoException;
import com.lionsun.cobranzas.exception.PagoNoEncontradoException;
import com.lionsun.cobranzas.mapper.PagoMapper;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.cobranzas.repository.PagoRepository;

import com.lionsun.cobranzas.service.PagoService;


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
	public PagoResponse registrarPago( CrearPagoRequest request) {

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
	        throw new PagoNoEncontradoException(
	                "Ya existe un pago con ese código único");
	    }

	    Cliente cliente =
	            clienteRepository.findById(
	                    request.getClienteId())
	            .orElseThrow(() ->
	                    new ExcepcionNegocio(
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
	@Transactional
	public PagoResponse actualizarPago(
	        Integer id,
	        EditarPagoRequest request) {

	    /*
	     * ========================================
	     * 1. Buscar pago
	     * ========================================
	     */
	    Pago pago = pagoRepository.findById(id)
	            .orElseThrow(() ->
	                    new PagoNoEncontradoException(
	                            "No existe el pago con id: " + id));

	    /*
	     * ========================================
	     * 2. Actualizar datos editables
	     * ========================================
	     */
	    pagoMapper.updateEntity(request, pago);

	    /*
	     * ========================================
	     * 3. Guardar cambios
	     * ========================================
	     */
	    Pago pagoActualizado = pagoRepository.save(pago);

	    /*
	     * ========================================
	     * 4. Retornar response
	     * ========================================
	     */
	    return pagoMapper.toResponse(pagoActualizado);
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
	                    new ExcepcionNegocio(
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
	                    new PagoNoEncontradoException(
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
	        throw new ExcepcionNegocio(
	                "Las fechas de inicio y fin son obligatorias");
	    }

	    if (fechaInicio.isAfter(fechaFin)) {
	        throw new ExcepcionNegocio(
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
	        throw new ClienteNoEncontradoException(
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
