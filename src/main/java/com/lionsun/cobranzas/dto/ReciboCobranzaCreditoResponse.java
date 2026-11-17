package com.lionsun.cobranzas.dto;

import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Resultado inmutable del ingreso; creditoGenerado no es el crédito actual del cliente. */
public record ReciboCobranzaCreditoResponse(int versionContrato, Integer operacionId,
 Integer cobranzaId, Integer pagoId, String codigoPago, BigDecimal monto,
 MetodoPago metodoPago, LocalDate fechaPago, LocalDate fechaAplicacion,
 ModoDistribucion modoDistribucion, List<ReciboCobranzaDistribuidaResponse.Aplicacion> aplicaciones,
 BigDecimal importeTotalAplicado, BigDecimal creditoGenerado, Integer actorId, Instant registradoEn) {}
