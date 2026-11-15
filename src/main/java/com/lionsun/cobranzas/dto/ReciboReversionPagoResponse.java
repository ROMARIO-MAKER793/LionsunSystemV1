package com.lionsun.cobranzas.dto;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
public record ReciboReversionPagoResponse(int versionContrato,Integer operacionId,Integer reversionId,Integer pagoId,
 BigDecimal montoRevertido,LocalDate fechaEfectiva,Instant registradoEn,List<Aplicacion> aplicaciones) {
 public record Aplicacion(Integer aplicacionId,Integer compensacionId,Integer guiaId,BigDecimal montoCompensado,BigDecimal saldoPendiente) {}
}
