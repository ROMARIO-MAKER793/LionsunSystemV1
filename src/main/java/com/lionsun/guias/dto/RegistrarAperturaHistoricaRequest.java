package com.lionsun.guias.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RegistrarAperturaHistoricaRequest(
        @NotNull @Positive Integer loteId, @NotNull @Positive Integer clienteId,
        @NotNull @Pattern(regexp="[0-9]{6}") String numeroGuia, @NotNull LocalDate fechaEntrega,
        @Positive Integer cantidadDocenas, @Positive Integer vendedorId,
        @NotBlank @Size(max=150) String referencia, @NotBlank @Size(max=1000) String motivo,
        @Size(max=1000) String observaciones,
        @Positive @Digits(integer=17,fraction=2) BigDecimal importeOriginal,
        @PositiveOrZero @Digits(integer=17,fraction=2) BigDecimal pagoPrevio,
        @NotNull @Positive @Digits(integer=17,fraction=2) BigDecimal saldoApertura,
        @Size(max=150) String referenciaConciliacion) {}
