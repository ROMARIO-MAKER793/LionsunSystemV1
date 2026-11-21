package com.lionsun.operaciones.service;

import java.time.LocalDate;
import com.lionsun.operaciones.dto.ReporteVentasResponse;
import com.lionsun.operaciones.dto.ReporteVentasResponse.*;
import com.lionsun.operaciones.dto.ReporteVentasAgrupacionesResponse;

public interface ReporteVentasService {
    ReporteVentasResponse obtener(LocalDate desde, LocalDate hasta, Integer vendedorId,
            Integer clienteId, Perspectiva perspectiva, int page, int size);
    ReporteVentasAgrupacionesResponse agrupar(LocalDate desde, LocalDate hasta, Integer vendedorId,
            Integer clienteId, Agrupacion agruparPor, int page, int size);
}
