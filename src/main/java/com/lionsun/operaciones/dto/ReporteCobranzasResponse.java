package com.lionsun.operaciones.dto;

import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record ReporteCobranzasResponse(Periodo periodo, Filtros filtros, Totales totales,
        Pagina<Evento> movimientos, Instant consultadoEn, String zonaNegocio) {
    public enum Agrupacion { METODO, COBRADOR }
    public enum Tipo { INGRESO_PAGO, REVERSION_PAGO }
    public record Periodo(LocalDate desde, LocalDate hasta) {}
    public record Filtros(Integer clienteId, MetodoPago metodoPago, Integer cobradorId) {}
    public record Persona(Integer id, String nombre) {}
    public record Totales(BigDecimal bruto, BigDecimal reversiones, BigDecimal neto,
            long cantidadIngresos, long cantidadReversiones) {}
    public record Evento(Tipo tipo, Integer referenciaId, Integer pagoId, String codigoPago,
            Integer cobranzaId, LocalDate fechaEfectiva, LocalDate fechaPagoOriginal, MetodoPago metodoPago,
            Persona cliente, Persona cobrador, Persona actor, Integer operacionId, Instant registradoEn,
            BigDecimal montoOriginal, BigDecimal importeNeto, String estadoPagoActual, String referenciaExterna) {}
    public record Pagina<T>(List<T> contenido, int page, int size, long totalElementos, long totalPaginas, boolean hasNext) {}
    public record Grupo(MetodoPago metodoPago, Persona cobrador, Totales totales) {}
}
