package com.lionsun.cobranzas.dto;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public record ReciboCobranzaDistribuidaResponse(int versionContrato,Integer operacionId,Integer cobranzaId,
 Integer pagoId,String codigoPago,BigDecimal monto,MetodoPago metodoPago,LocalDate fechaPago,
 LocalDate fechaAplicacion,List<Aplicacion> aplicaciones) {
 public record Aplicacion(Integer aplicacionId,Integer guiaId,BigDecimal importeAplicado,BigDecimal saldoPendiente) {}
}