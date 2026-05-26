package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.DetalleVentaUpdateRequest;
import com.lionsun.dto.response.DetalleVentaResponse;
import com.lionsun.entity.DetalleVenta;
import com.lionsun.exception.BusinessException;
import com.lionsun.mapper.DetalleVentaMapper;
import com.lionsun.repository.DetalleVentaRepository;
import com.lionsun.services.DetalleVentaService;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class DetalleVentaServiceImpl implements DetalleVentaService {
	
	
	public final DetalleVentaRepository detalleVentaRepository;
	public final DetalleVentaMapper detalleVentaMapper;

    

	@Override
	@Transactional(readOnly = true)
	public DetalleVentaResponse obtenerDetallePorId(Integer id) {
		
		/*
	    ========================================
	    VALIDACIÓN Y CONSULTA
	    ========================================
	    */

	    DetalleVenta detalleVenta =
	            detalleVentaRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Detalle de venta no encontrado con ID: "
	                                    + id));

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return detalleVentaMapper
	            .toResponse(detalleVenta);
	}

	@Override
	@Transactional(readOnly = true)
	public List<DetalleVentaResponse> listarPorVenta(Integer ventaId) {
		
		 /*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<DetalleVenta> detallesVenta =
	            detalleVentaRepository
	                    .findByVentaId(ventaId);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return detallesVenta.stream()
	            .map(detalleVentaMapper::toResponse)
	            .toList();
		
	}

	@Override
	@Transactional(readOnly = true)
	public List<DetalleVentaResponse> listarPorProducto(Integer productoId) {
		
		/*
	    ========================================
	    CONSULTA
	    ========================================
	    */

	    List<DetalleVenta> detallesVenta =
	            detalleVentaRepository
	                    .findByProductoId(productoId);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return detallesVenta.stream()
	            .map(detalleVentaMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional
	public DetalleVentaResponse actualizarCantidad(Integer id, DetalleVentaUpdateRequest request) {
		
		
		 /*
	    ========================================
	    VALIDACIÓN Y CONSULTA
	    ========================================
	    */

	    DetalleVenta detalleVenta =
	            detalleVentaRepository.findById(id)
	            .orElseThrow(() ->
	                    new BusinessException(
	                            "Detalle de venta no encontrado con ID: "
	                                    + id));

	    /*
	    ========================================
	    ACTUALIZACIÓN DE CAMPOS
	    ========================================
	    */

	    detalleVentaMapper.updateEntityFromRequest(
	            request,
	            detalleVenta);

	    /*
	    ========================================
	    RECÁLCULO DE SUBTOTAL
	    ========================================
	    */

	    BigDecimal subtotal =
	            detalleVenta.getPrecioUnitario()
	                    .multiply(
	                            BigDecimal.valueOf(
	                                    detalleVenta.getCantidad()));

	    detalleVenta.setSubtotal(subtotal);

	    /*
	    ========================================
	    PERSISTENCIA
	    ========================================
	    */

	    DetalleVenta detalleActualizado =
	            detalleVentaRepository
	                    .save(detalleVenta);

	    /*
	    ========================================
	    ENTITY → RESPONSE DTO
	    ========================================
	    */

	    return detalleVentaMapper
	            .toResponse(detalleActualizado);
	}
	
	

}
