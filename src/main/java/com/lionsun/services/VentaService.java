package com.lionsun.services;

import java.time.LocalDate;
import java.util.List;

import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.request.VentaUpdateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;

public interface VentaService {

    VentaResponse registrarVenta(VentaCreateRequest request);

    VentaResponse obtenerVentaPorId(Integer id);

    VentaResponse obtenerVentaPorNumeroGuia(String numeroGuia);

    List<VentaResponse> listarVentas();

    List<VentaResponse> listarVentasPorCliente(Integer clienteId);

    List<VentaResponse> listarVentasPorEstado(EstadoVenta estado);

    List<VentaResponse> listarVentasPorEstadoPago(EstadoPago estadoPago);

    List<VentaResponse> listarVentasPorFecha(
            LocalDate fechaInicio,
            LocalDate fechaFin);

    VentaResponse actualizarVenta(
            Integer ventaId,
            VentaUpdateRequest request);

    VentaResponse actualizarEstadoVenta(
            Integer ventaId,
            EstadoVenta estado);

    VentaResponse actualizarEstadoPago(
            Integer ventaId,
            EstadoPago estadoPago);

    VentaResponse anularVenta(Integer ventaId);
}