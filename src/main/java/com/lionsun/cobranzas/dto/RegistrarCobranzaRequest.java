package com.lionsun.cobranzas.dto;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
public record RegistrarCobranzaRequest(@NotNull @Positive Integer clienteId,
 @Positive Integer guiaId, @NotNull BigDecimal monto, @NotNull MetodoPago metodoPago,
 @NotNull LocalDate fechaPago, @Size(max=100) String referencia, @Size(max=1000) String observaciones, ModoDistribucion modoDistribucion, java.util.List<AplicacionManualRequest> aplicaciones) {
 public RegistrarCobranzaRequest(Integer clienteId,Integer guiaId,BigDecimal monto,MetodoPago metodoPago,
     LocalDate fechaPago,String referencia,String observaciones) {
  this(clienteId,guiaId,monto,metodoPago,fechaPago,referencia,observaciones,null,null);
 }
 public RegistrarCobranzaRequest(Integer clienteId,Integer guiaId,BigDecimal monto,MetodoPago metodoPago,
     LocalDate fechaPago,String referencia,String observaciones,ModoDistribucion modoDistribucion) {
  this(clienteId,guiaId,monto,metodoPago,fechaPago,referencia,observaciones,modoDistribucion,null);
 }
 public boolean esManual() {return modoDistribucion==ModoDistribucion.MANUAL;}
 public boolean esFifo() {return modoDistribucion==ModoDistribucion.FIFO;}
}