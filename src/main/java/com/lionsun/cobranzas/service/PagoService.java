package com.lionsun.cobranzas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.lionsun.cobranzas.dto.CrearPagoRequest;
import com.lionsun.cobranzas.dto.EditarPagoRequest;
import com.lionsun.cobranzas.dto.PagoResponse;

public interface PagoService {

    PagoResponse registrarPago(CrearPagoRequest request);

    PagoResponse actualizarPago( Integer id,EditarPagoRequest request);

    PagoResponse obtenerPagoPorId( Integer id);

    PagoResponse obtenerPagoPorCodigoUnico(String codigoUnico);

    List<PagoResponse> listarPagos();

    List<PagoResponse> listarPagosPorCliente(Integer clienteId);

    List<PagoResponse> listarPagosPorFecha(LocalDate fechaInicio,LocalDate fechaFin);

    BigDecimal obtenerTotalPagadoCliente(Integer clienteId);
}