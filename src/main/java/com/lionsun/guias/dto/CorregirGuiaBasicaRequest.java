package com.lionsun.guias.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import tools.jackson.databind.annotation.JsonDeserialize;

/** Los setters registran presencia: ausente conserva; null explícito no es ausencia. */
public class CorregirGuiaBasicaRequest {
 @NotNull @PositiveOrZero private Long version;
 @NotBlank @Size(max=1000) private String motivo;
 private Integer cantidadDocenas;
 private LocalDate fechaEntrega;
 private String observaciones;
 private boolean docenasPresentes,fechaPresente,observacionesPresentes;
 public Long getVersion() {return version;}
 public void setVersion(Long value) {version=value;}
 public String getMotivo() {return motivo;}
 public void setMotivo(String value) {motivo=value;}
 public Integer getCantidadDocenas() {return cantidadDocenas;}
 @JsonSetter @JsonDeserialize(using=DocenasDeserializer.class)
 public void setCantidadDocenas(Integer value) {cantidadDocenas=value;docenasPresentes=true;}
 public LocalDate getFechaEntrega() {return fechaEntrega;}
 @JsonSetter public void setFechaEntrega(LocalDate value) {fechaEntrega=value;fechaPresente=true;}
 public String getObservaciones() {return observaciones;}
 @JsonSetter public void setObservaciones(String value) {observaciones=value;observacionesPresentes=true;}
 public boolean tieneDocenas() {return docenasPresentes;}
 public boolean tieneFecha() {return fechaPresente;}
 public boolean tieneObservaciones() {return observacionesPresentes;}
}
