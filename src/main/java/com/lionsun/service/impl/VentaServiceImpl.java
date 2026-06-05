package com.lionsun.service.impl;

import java.time.LocalDate;
import java.util.List;
import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.request.VentaUpdateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;
import com.lionsun.services.VentaService;

public class VentaServiceImpl implements VentaService {

	@Override
	public VentaResponse registrarVenta(VentaCreateRequest request) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse obtenerVentaPorId(Integer id) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse obtenerVentaPorNumeroGuia(String numeroGuia) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<VentaResponse> listarVentas() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<VentaResponse> listarVentasPorCliente(Integer clienteId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<VentaResponse> listarVentasPorEstado(EstadoVenta estado) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<VentaResponse> listarVentasPorEstadoPago(EstadoPago estadoPago) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<VentaResponse> listarVentasPorFecha(LocalDate fechaInicio, LocalDate fechaFin) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse actualizarVenta(Integer ventaId, VentaUpdateRequest request) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse actualizarEstadoVenta(Integer ventaId, EstadoVenta estado) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse actualizarEstadoPago(Integer ventaId, EstadoPago estadoPago) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public VentaResponse anularVenta(Integer ventaId) {
		// TODO Auto-generated method stub
		return null;
	}

}
