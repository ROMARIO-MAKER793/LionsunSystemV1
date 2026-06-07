package com.lionsun.services;

import java.time.LocalDateTime;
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

    List<VentaResponse> listarVentasPorEstadoVenta(EstadoVenta estado);

    List<VentaResponse> listarVentasPorEstadoPago(EstadoPago estadoPago);

    List<VentaResponse> listarVentasPorFecha(
            LocalDateTime fechaInicio,
            LocalDateTime fechaFin);
    
    
    VentaResponse actualizarVenta(
            Integer ventaId,
            VentaUpdateRequest request);
    
    //Metodos que se usaran en la V2
    VentaResponse actualizarEstadoVenta(
            Integer ventaId,
            EstadoVenta estado);
    
    
    //Metodos que se usaran en la V2
    VentaResponse actualizarEstadoPago(
            Integer ventaId,
            EstadoPago estadoPago);
    
    VentaResponse confirmarVenta(Integer ventaId);
   
    VentaResponse cancelarVenta(Integer ventaId);
    void anularVenta(Integer ventaId);
}