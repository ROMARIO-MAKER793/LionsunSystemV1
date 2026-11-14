package com.lionsun.guias.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CorregirImporteGuiaRequest(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max=1000) String motivo,
        @NotNull @Positive BigDecimal nuevoImporte) {}
