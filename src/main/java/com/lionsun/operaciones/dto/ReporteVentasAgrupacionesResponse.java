package com.lionsun.operaciones.dto;

import java.time.Instant;
import com.lionsun.operaciones.dto.ReporteVentasResponse.*;

public record ReporteVentasAgrupacionesResponse(Periodo periodo, Filtros filtros,
        VentasPorEntrega ventasPorEntrega, MovimientosPeriodo movimientosVentasPeriodo,
        Agrupacion agruparPor, Pagina<Grupo> grupos, Instant consultadoEn, String zonaNegocio) {}
