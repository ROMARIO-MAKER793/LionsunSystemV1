package com.lionsun.operaciones.service;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.Orden;
public interface ReporteDeudoresService {
    ReporteDeudoresResponse listar(Integer clienteId, Orden orden, int page, int size);
    ReporteGuiasPendientesResponse guias(Integer clienteId, int page, int size);
}
