package com.lionsun.guias.dto;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
public record RegistrarGuiaRequest(
 @NotNull @Positive Integer clienteId,
 @NotNull @Pattern(regexp="[0-9]{6}") String numeroGuia,
 @NotNull LocalDate fechaEntrega,
 @tools.jackson.databind.annotation.JsonDeserialize(using=DocenasDeserializer.class)
 @NotNull @Positive Integer cantidadDocenas,
 @NotNull @DecimalMin(value="0",inclusive=false) @Digits(integer=17,fraction=2) BigDecimal importeTotal,
 @Size(max=1000) String observaciones,
 @Positive Integer vendedorId) {}
