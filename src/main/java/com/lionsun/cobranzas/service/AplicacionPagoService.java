package com.lionsun.cobranzas.service;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.cobranzas.dto.CrearAplicacionPagoRequest;
import com.lionsun.cobranzas.dto.AplicacionPagoResponse;


public interface AplicacionPagoService {

    AplicacionPagoResponse aplicarPagoAVenta(
            CrearAplicacionPagoRequest request);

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