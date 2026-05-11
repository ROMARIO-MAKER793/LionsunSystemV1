package com.lionsun.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.lionsun.entity.Pago;

public interface PagoService {
		
	Pago registrarPago(Pago pago);
	
	Pago obtenerPagoPorId(Integer id);
	
	Pago obtenerPagoPorCodigoUnico(String codigoUnico);
	
	List<Pago> listarPagos();
	
	List<Pago> listarPagosPorClientes(Integer clienteId);
	
	List<Pago> listarPagosPorFecha(LocalDate fechaInicio , LocalDate fechaFin);
	
	BigDecimal obtenerTotalPagadoCliente(Integer clienteId);
}
