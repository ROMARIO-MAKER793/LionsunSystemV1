package com.lionsun.operaciones.dto;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record ReporteDeudoresResponse(LocalDate fechaConsulta, Instant consultadoEn, String zonaNegocio,
        Filtros filtros, Orden orden, Totales totales, Pagina<ClienteDeudor> clientes) {
    public enum Orden { ANTIGUEDAD, DEUDA }
    public enum Tramo { DIAS_0_30, DIAS_31_60, DIAS_61_90, MAS_90 }
    public record Filtros(Integer clienteId) {}
    public record ImporteTramo(Tramo tramo, BigDecimal importePendiente, long cantidadGuiasPendientes) {}
    public record UltimoPagoReal(LocalDate fechaPago, long cantidadPagosEnFecha, long cantidadRevertidosEnFecha) {}
    public record ClienteDeudor(Integer clienteId, String nombre, boolean activo, BigDecimal deudaPendienteTotal,
            long cantidadGuiasPendientes, BigDecimal creditoDisponible, LocalDate fechaEntregaPendienteMasAntigua,
            Integer diasAntiguedadMaxima, List<ImporteTramo> tramos, UltimoPagoReal ultimoPagoReal) {}
    public record Totales(long cantidadClientesDeudores, BigDecimal deudaPendienteTotal, long cantidadGuiasPendientes,
            BigDecimal creditoDisponibleClientesDeudores, List<ImporteTramo> tramos) {}
    public record Guia(Integer id, String numeroGuia, LocalDate fechaEntrega, Integer cantidadDocenas,
            BigDecimal importeVigente, BigDecimal aplicadoNeto, BigDecimal saldoPendiente, int diasAntiguedad, Tramo tramo) {}
    public record Pagina<T>(List<T> contenido, int page, int size, long totalElementos, long totalPaginas, boolean hasNext) {}
}
