package com.lionsun.cobranzas.dto;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
public record ReciboCobranzaResponse(int versionContrato,Integer operacionId,Integer cobranzaId,
 Integer pagoId,Integer aplicacionId,String codigoPago,BigDecimal monto,MetodoPago metodoPago,
 LocalDate fechaPago,LocalDate fechaAplicacion,BigDecimal importeAplicado,BigDecimal saldoPendiente) {}