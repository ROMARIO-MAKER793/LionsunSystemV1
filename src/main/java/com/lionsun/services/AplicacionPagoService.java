package com.lionsun.services;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.dto.request.AplicacionPagoCreateRequest;
import com.lionsun.dto.response.AplicacionPagoResponse;


public interface AplicacionPagoService {

    AplicacionPagoResponse aplicarPagoAVenta(
            AplicacionPagoCreateRequest request);

    List<AplicacionPagoResponse> listarPorPago(
            Integer pagoId);

    List<AplicacionPagoResponse> listarPorVenta(
            Integer ventaId);

    BigDecimal obtenerTotalAplicadoPorVenta(
            Integer ventaId);

    BigDecimal obtenerTotalAplicadoPorPago(
            Integer pagoId);

    void eliminarAplicacion(
            Integer id);
}