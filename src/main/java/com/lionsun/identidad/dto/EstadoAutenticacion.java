package com.lionsun.identidad.dto;

import com.lionsun.identidad.entity.RolUsuario;

/** Proyección mínima para revalidar una sesión sin cargar el hash de contraseña. */
public interface EstadoAutenticacion {
    Integer getId();
    Boolean getActivo();
    RolUsuario getRol();
}
