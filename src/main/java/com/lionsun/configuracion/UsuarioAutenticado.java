package com.lionsun.configuracion;

import com.lionsun.identidad.entity.Usuario;
import java.io.Serial;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

/** User borra la contraseña al finalizar AuthenticationManager.authenticate. */
public final class UsuarioAutenticado extends User {
    @Serial private static final long serialVersionUID = 1L;
    private final Integer id;

    public UsuarioAutenticado(Usuario usuario) {
        super(usuario.getUsername(), usuario.getPasswordHash(), Boolean.TRUE.equals(usuario.getActivo()),
                true, true, true, AuthorityUtils.createAuthorityList("ROLE_" + usuario.getRol().name()));
        this.id = usuario.getId();
    }

    public Integer getId() { return id; }
}
