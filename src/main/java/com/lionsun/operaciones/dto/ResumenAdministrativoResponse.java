package com.lionsun.operaciones.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Flujos por período y saldos actuales: no representa un corte histórico. */
public record ResumenAdministrativoResponse(
        Periodo periodo, VentasPorEntrega ventasPorEntrega,
        MovimientosVentasPeriodo movimientosVentasPeriodo, CobranzasPeriodo cobranzasPeriodo,
        SaldosActuales saldosActuales, AnulacionesPeriodo anulacionesPeriodo,
        Instant consultadoEn, String zonaNegocio) {
    public record Periodo(LocalDate desde, LocalDate hasta) {}
    public record VentasPorEntrega(BigDecimal importeInicial, BigDecimal correccionesNetasAcumuladas,
            BigDecimal anulacionesAcumuladas, BigDecimal importeVigenteActual, long cantidadGuiasEntregadas) {}
    public record MovimientosVentasPeriodo(BigDecimal iniciales, BigDecimal cargosCorreccion,
            BigDecimal abonosCorreccion, BigDecimal anulaciones, BigDecimal neto) {}
    public record CobranzasPeriodo(BigDecimal bruto, BigDecimal reversiones, BigDecimal neto) {}
    public record SaldosActuales(BigDecimal deudaTotal, BigDecimal creditoDisponible,
            long guiasNoAnuladas, long clientesConDeuda) {}
    public record AnulacionesPeriodo(long cantidad) {}
}
