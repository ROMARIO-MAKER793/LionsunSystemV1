package com.lionsun.identidad.mapper;

import org.springframework.stereotype.Component;

import com.lionsun.identidad.dto.UsuarioResponse;
import com.lionsun.identidad.entity.Usuario;

@Component
public class UsuarioMapper {

    public UsuarioResponse toResponse(
            Usuario usuario) {

        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .username(usuario.getUsername())
                .rol(usuario.getRol())
                .activo(usuario.getActivo())
                .build();
    }

}
