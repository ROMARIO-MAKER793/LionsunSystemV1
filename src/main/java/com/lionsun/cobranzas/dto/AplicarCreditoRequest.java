package com.lionsun.cobranzas.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record AplicarCreditoRequest(@NotNull @Positive Integer guiaId,
 @NotNull BigDecimal monto, @NotBlank @Size(max=1000) String motivo) {}
