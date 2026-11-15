package com.lionsun.cobranzas.dto;
import java.time.Instant;
public record CobranzaConsultaResponse(Integer cobranzaId,Persona cliente,Persona responsable,Integer operacionId,Instant registradoEn,PagoConsultaResponse pago) {
 public record Persona(Integer id,String nombre) {}
}