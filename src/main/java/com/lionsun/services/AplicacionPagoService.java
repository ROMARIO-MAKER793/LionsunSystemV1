package com.lionsun.services;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.entity.AplicacionPago;

public interface AplicacionPagoService {
	
	AplicacionPago aplicarPagoAVenta(Integer pagoId, Integer ventaId, BigDecimal montoAplicado);
	
	List<AplicacionPago> listarPorPago(Integer pagoId);
	
	List<AplicacionPago> listarPorVenta(Integer ventaId);
	
	BigDecimal obtenerTotalAplicadoPorVenta(Integer ventaId);
	
	BigDecimal obtenerTotalAplicadoPorPago(Integer pagoId);
	
	void eliminarAplicacion(Integer id);

}
