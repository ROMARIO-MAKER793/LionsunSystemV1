package com.lionsun.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.lionsun.dto.request.PagoCreateRequest;
import com.lionsun.dto.request.PagoUpdateRequest;
import com.lionsun.dto.response.PagoResponse;

public interface PagoService {

    PagoResponse registrarPago(PagoCreateRequest request);

    PagoResponse actualizarPago( Integer id,PagoUpdateRequest request);

    PagoResponse obtenerPagoPorId( Integer id);

    PagoResponse obtenerPagoPorCodigoUnico(String codigoUnico);

    List<PagoResponse> listarPagos();

    List<PagoResponse> listarPagosPorCliente(Integer clienteId);

    List<PagoResponse> listarPagosPorFecha(LocalDate fechaInicio,LocalDate fechaFin);

    BigDecimal obtenerTotalPagadoCliente(Integer clienteId);
}