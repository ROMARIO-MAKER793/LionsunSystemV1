package com.lionsun.operaciones.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReporteVentasResponse(Periodo periodo, Filtros filtros,
        VentasPorEntrega ventasPorEntrega, MovimientosPeriodo movimientosVentasPeriodo,
        Perspectiva perspectiva, Pagina<Guia> guias, Instant consultadoEn, String zonaNegocio) {
    public enum Perspectiva { ENTREGA, MOVIMIENTOS }
    public enum Agrupacion { VENDEDOR, CLIENTE }
    public record Periodo(LocalDate desde, LocalDate hasta) {}
    public record Filtros(Integer vendedorId, Integer clienteId) {}
    public record VentasPorEntrega(BigDecimal importeInicial, BigDecimal correccionesNetasAcumuladas,
            BigDecimal anulacionesAcumuladas, BigDecimal importeVigenteActual, long cantidadGuiasEntregadas) {}
    public record MovimientosPeriodo(BigDecimal iniciales, BigDecimal cargosCorreccion,
            BigDecimal abonosCorreccion, BigDecimal anulaciones, BigDecimal neto, long cantidadGuiasConMovimientos) {}
    public record ImportesAcumulados(BigDecimal importeInicial, BigDecimal correccionesNetasAcumuladas,
            BigDecimal anulacionesAcumuladas, BigDecimal importeVigenteActual) {}
    public record Guia(Integer id, String numeroGuia, Integer clienteId, String clienteNombre,
            Integer vendedorId, String vendedorNombre, LocalDate fechaEntrega, Integer cantidadDocenas,
            String estado, LocalDate fechaAnulacion, ImportesAcumulados importesAcumulados,
            MovimientosPeriodo movimientosPeriodo, LocalDate ultimaFechaMovimientoPeriodo) {}
    public record Pagina<T>(List<T> contenido, int page, int size, long totalElementos,
            long totalPaginas, boolean hasNext) {}
    public record Grupo(Integer id, String nombre, VentasPorEntrega ventasPorEntrega,
            MovimientosPeriodo movimientosVentasPeriodo) {}
}
