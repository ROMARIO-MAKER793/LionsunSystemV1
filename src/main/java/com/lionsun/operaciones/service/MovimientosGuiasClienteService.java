package com.lionsun.operaciones.service;
import com.lionsun.operaciones.dto.MovimientosGuiasClienteResponse;
public interface MovimientosGuiasClienteService {
    MovimientosGuiasClienteResponse listar(Integer clienteId, Integer guiaId, int page, int size);
}
