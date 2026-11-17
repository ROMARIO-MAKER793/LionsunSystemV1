package com.lionsun.cobranzas.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReciboAplicacionCreditoResponse(int versionContrato, Integer operacionId,
 Integer clienteId, Integer guiaId, Integer actorId, Instant registradoEn,
 LocalDate fechaEfectiva, String motivo, BigDecimal importeTotalAplicado,
 List<Aplicacion> aplicaciones, BigDecimal creditoRestante, BigDecimal saldoGuia) {
 public record Aplicacion(Integer aplicacionId, Integer pagoId, String codigoPago,
   int secuencia, BigDecimal importeAplicado) {}
}
