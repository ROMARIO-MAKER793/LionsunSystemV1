package com.lionsun.clientes.dto;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import com.lionsun.cobranzas.entity.MetodoPago;
public record EstadoCuentaResponse(Cliente cliente, BigDecimal deudaPendienteTotal,
    long cantidadGuiasPendientes, BigDecimal importeVigenteTotal, BigDecimal totalAplicado, UltimoPago ultimoPago,
    BigDecimal creditoDisponible) {
    public record Cliente(Integer id, String nombre) {}
    public record UltimoPago(Integer pagoId, String codigoPago, Integer cobranzaId, BigDecimal monto,
        MetodoPago metodoPago, LocalDate fechaPago, Integer operacionId, Instant registradoEn) {}
}
