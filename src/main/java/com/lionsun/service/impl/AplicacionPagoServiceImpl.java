package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.AplicacionPagoCreateRequest;
import com.lionsun.dto.response.AplicacionPagoResponse;
import com.lionsun.entity.AplicacionPago;
import com.lionsun.entity.Pago;
import com.lionsun.entity.Venta;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.PagoNotFoundException;
import com.lionsun.exception.VentaNotFoundException;
import com.lionsun.mapper.AplicacionPagoMapper;
import com.lionsun.repository.AplicacionPagoRepository;
import com.lionsun.repository.PagoRepository;
import com.lionsun.repository.VentaRepository;
import com.lionsun.services.AplicacionPagoService;
import lombok.RequiredArgsConstructor;


@Service
@Transactional
@RequiredArgsConstructor
public class AplicacionPagoServiceImpl  implements AplicacionPagoService{
	
	
	private final AplicacionPagoRepository aplicacionPagoRepository;
	
	private final AplicacionPagoMapper aplicacionPagoMapper;
	
	private final VentaRepository ventaRepository;
	
	private final PagoRepository pagoRepository;
	
	@Override
	public AplicacionPagoResponse aplicarPagoAVenta(
	        AplicacionPagoCreateRequest request) {

	    /*
	    ========================================
	    VALIDACIONES DE ENTRADA
	    ========================================
	    */

	    if (request == null) {
	        throw new BusinessException(
	                "La solicitud de aplicación de pago no puede ser nula");
	    }

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE PAGO
	    ========================================
	    */

	    Pago pago = pagoRepository.findById(
	            request.getPagoId())
	            .orElseThrow(() ->
	                    new PagoNotFoundException(
	                            "No existe un pago con ID: "
	                                    + request.getPagoId()));

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE VENTA
	    ========================================
	    */

	    Venta venta = ventaRepository.findById(
	            request.getVentaId())
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "No existe una venta con ID: "
	                                    + request.getVentaId()));

	    /*
	    ========================================
	    VALIDAR MONTO APLICADO
	    ========================================
	    */

	    if (request.getMontoAplicado() == null
	            || request.getMontoAplicado()
	                    .compareTo(BigDecimal.ZERO) <= 0) {

	        throw new BusinessException(
	                "El monto aplicado debe ser mayor a cero");
	    }

	    /*
	    ========================================
	    MAPEAR REQUEST A ENTITY
	    ========================================
	    */

	    AplicacionPago aplicacionPago =
	            aplicacionPagoMapper.toEntity(
	                    request,
	                    pago,
	                    venta);

	    /*
	    ========================================
	    GUARDAR APLICACIÓN
	    ========================================
	    */

	    AplicacionPago aplicacionGuardada =
	            aplicacionPagoRepository.save(
	                    aplicacionPago);

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return aplicacionPagoMapper.toResponse(
	            aplicacionGuardada);
	}

	@Override
	public List<AplicacionPagoResponse> listarPorPago(
	        Integer pagoId) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE PAGO
	    ========================================
	    */

	    if (!pagoRepository.existsById(pagoId)) {

	        throw new PagoNotFoundException(
	                "No existe un pago con ID: "
	                        + pagoId);
	    }

	    /*
	    ========================================
	    OBTENER APLICACIONES DEL PAGO
	    ========================================
	    */

	    List<AplicacionPago> aplicaciones =
	            aplicacionPagoRepository.findByPagoId(
	                    pagoId);

	    /*
	    ========================================
	    MAPEAR ENTITY → RESPONSE
	    ========================================
	    */

	    return aplicaciones.stream()
	            .map(aplicacionPagoMapper::toResponse)
	            .toList();
	}
	
	@Override
	public List<AplicacionPagoResponse> listarPorVenta(
	        Integer ventaId) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE VENTA
	    ========================================
	    */

	    if (!ventaRepository.existsById(ventaId)) {

	        throw new VentaNotFoundException(
	                "No existe una venta con ID: "
	                        + ventaId);
	    }

	    /*
	    ========================================
	    OBTENER APLICACIONES DE LA VENTA
	    ========================================
	    */

	    List<AplicacionPago> aplicaciones =
	            aplicacionPagoRepository.findByVentaId(
	                    ventaId);

	    /*
	    ========================================
	    MAPEAR ENTITY → RESPONSE
	    ========================================
	    */

	    return aplicaciones.stream()
	            .map(aplicacionPagoMapper::toResponse)
	            .toList();
	}

	@Override
	public BigDecimal obtenerTotalAplicadoPorVenta(
	        Integer ventaId) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE VENTA
	    ========================================
	    */

	    if (!ventaRepository.existsById(ventaId)) {

	        throw new VentaNotFoundException(
	                "No existe una venta con ID: "
	                        + ventaId);
	    }

	    /*
	    ========================================
	    OBTENER APLICACIONES DE LA VENTA
	    ========================================
	    */

	    List<AplicacionPago> aplicaciones =
	            aplicacionPagoRepository.findByVentaId(
	                    ventaId);

	    /*
	    ========================================
	    SUMAR MONTO APLICADO
	    ========================================
	    */

	    return aplicaciones.stream()
	            .map(AplicacionPago::getMontoAplicado)
	            .reduce(
	                    BigDecimal.ZERO,
	                    BigDecimal::add);
	}

	@Override
	public BigDecimal obtenerTotalAplicadoPorPago(
	        Integer pagoId) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE PAGO
	    ========================================
	    */

	    if (!pagoRepository.existsById(pagoId)) {

	        throw new PagoNotFoundException(
	                "No existe un pago con ID: "
	                        + pagoId);
	    }

	    /*
	    ========================================
	    OBTENER APLICACIONES DEL PAGO
	    ========================================
	    */

	    List<AplicacionPago> aplicaciones =
	            aplicacionPagoRepository.findByPagoId(
	                    pagoId);

	    /*
	    ========================================
	    SUMAR MONTO APLICADO
	    ========================================
	    */

	    return aplicaciones.stream()
	            .map(AplicacionPago::getMontoAplicado)
	            .reduce(
	                    BigDecimal.ZERO,
	                    BigDecimal::add);
	}

	@Override
	public void eliminarAplicacion(
	        Integer id) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA
	    ========================================
	    */

	    AplicacionPago aplicacionPago =
	            aplicacionPagoRepository.findById(id)
	                    .orElseThrow(() ->
	                            new BusinessException(
	                                    "No existe una aplicación de pago con ID: "
	                                            + id));

	    /*
	    ========================================
	    DESACTIVAR APLICACIÓN
	    ========================================
	    */

	    aplicacionPago.setActivo(false);

	    /*
	    ========================================
	    GUARDAR CAMBIOS
	    ========================================
	    */

	    aplicacionPagoRepository.save(
	            aplicacionPago);
	}
}
