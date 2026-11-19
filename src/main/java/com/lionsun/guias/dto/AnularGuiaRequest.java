package com.lionsun.guias.dto;
import jakarta.validation.constraints.*;
public record AnularGuiaRequest(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000) String motivo) {}
