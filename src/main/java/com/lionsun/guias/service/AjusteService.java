package com.lionsun.guias.service;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.guias.dto.CrearAjusteRequest;
import com.lionsun.guias.dto.AjusteResponse;

public interface AjusteService {

    AjusteResponse registrarAjuste(
            CrearAjusteRequest request);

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