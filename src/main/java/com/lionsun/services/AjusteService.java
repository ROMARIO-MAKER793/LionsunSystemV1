package com.lionsun.services;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.dto.request.AjusteCreateRequest;
import com.lionsun.dto.response.AjusteResponse;

public interface AjusteService {

    AjusteResponse registrarAjuste(
            AjusteCreateRequest request);

    AjusteResponse obtenerPorId(Integer id);

    List<AjusteResponse> listarAjustes();

    List<AjusteResponse> listarPorCliente(
            Integer clienteId);

    List<AjusteResponse> listarPorVenta(
            Integer ventaId);

    BigDecimal obtenerTotalAjustesPorCliente(
            Integer clienteId);

    void eliminarAjuste(Integer id);
}