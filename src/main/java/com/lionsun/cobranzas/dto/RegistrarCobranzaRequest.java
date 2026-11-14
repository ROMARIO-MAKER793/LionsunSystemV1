package com.lionsun.cobranzas.dto;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
public record RegistrarCobranzaRequest(@NotNull @Positive Integer clienteId,
 @NotNull @Positive Integer guiaId, @NotNull BigDecimal monto, @NotNull MetodoPago metodoPago,
 @NotNull LocalDate fechaPago, @Size(max=100) String referencia, @Size(max=1000) String observaciones) {}