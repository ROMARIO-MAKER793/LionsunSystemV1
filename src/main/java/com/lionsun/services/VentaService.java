package com.lionsun.services;


import java.util.List;
import java.time.LocalDate;
import com.lionsun.entity.Venta;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;

public interface VentaService {
	
	Venta registraVenta(Venta venta);
	
	Venta obtenerVentaPorId(Integer id);
	
	Venta obtenerVentaPorNumeroGuia(String numeroGuia);
	
	List<Venta> listarVentas();
	
	List<Venta> listarVentasPorCliente(Integer clienteId);
	
	List<Venta> listarVentasPorEstado(EstadoVenta estado);
	
	List<Venta> listarVentasPorEstadoPago(EstadoPago estadoPago);
	
	List<Venta> listarVentasPorFecha(LocalDate fechaInicio , LocalDate fechaFin);
	
	Venta actualizarEstadoVenta(Integer ventaId , EstadoVenta estado);
	
	Venta actualizarEstadoPago(Integer ventaId, EstadoPago estadoPago);
	
	void anularVenta(Integer ventaId);
}
