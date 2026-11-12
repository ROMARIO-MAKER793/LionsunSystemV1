package com.lionsun.identidad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** El rol lo fija el servicio; la contraseña solo pertenece al contrato de entrada. */
public record CrearVendedorRequest(@NotBlank @Size(max = 100) String nombre,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,50}") String username,
        @NotNull @Size(min = 12, max = 72) String password) {
    @Override public String toString() { return "CrearVendedorRequest[REDACTED]"; }
}
