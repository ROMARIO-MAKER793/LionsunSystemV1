package com.lionsun.operaciones.dto;
import java.time.Instant;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.*;
public record ReporteCobranzasAgrupacionesResponse(Periodo periodo, Filtros filtros, Totales totales,
        Agrupacion agruparPor, Pagina<Grupo> grupos, Instant consultadoEn, String zonaNegocio) {}
