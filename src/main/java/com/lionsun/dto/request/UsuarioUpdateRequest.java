package com.lionsun.dto.request;

import com.lionsun.enums.RolUsuario;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request para actualizar usuario
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioUpdateRequest {

    private String nombre;

    private String username;

    private String password;

    private RolUsuario rol;

    //private Boolean activo;
}
