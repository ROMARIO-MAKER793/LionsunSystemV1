package com.lionsun.clientes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearClienteRequest(@NotBlank @Size(max = 100) String nombre,
                                  @Size(max = 20) String documento,
                                  @Size(max = 20) String telefono,
                                  @Size(max = 150) String direccion) {}
