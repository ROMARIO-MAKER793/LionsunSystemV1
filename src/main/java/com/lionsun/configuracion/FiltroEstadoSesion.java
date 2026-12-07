package com.lionsun.configuracion;

import com.lionsun.identidad.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/** Revalida cuenta y permisos; no autentica contraseñas ni cambia autoridades en sesión. */
final class FiltroEstadoSesion extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;

    FiltroEstadoSesion(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        // El shell público debe poder cargar incluso con sesión vencida o SQL no disponible.
        // La identidad y el rol se siguen revalidando al acceder a las API protegidas.
        if (ControladorFrontend.esRutaPublica(request)) return true;
        String ruta = request.getServletPath();
        return (request.getMethod().equals("GET") && ruta.equals("/api/auth/csrf"))
                || (request.getMethod().equals("POST")
                    && (ruta.equals("/api/auth/login") || ruta.equals("/api/auth/logout")));
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            boolean vigente;
            try {
                var estado = usuarios.findEstadoAutenticacionByUsername(auth.getName());
                // Spring Security 7 también añade FACTOR_PASSWORD: no es un rol de negocio.
                var roles = auth.getAuthorities().stream().map(a -> a.getAuthority())
                        .filter(a -> a.startsWith("ROLE_")).collect(Collectors.toSet());
                vigente = auth.getPrincipal() instanceof UsuarioAutenticado usuario && estado.isPresent()
                        && Objects.equals(usuario.getId(), estado.get().getId())
                        && Boolean.TRUE.equals(estado.get().getActivo()) && estado.get().getRol() != null
                        && roles.equals(Set.of("ROLE_" + estado.get().getRol().name()));
            } catch (DataAccessException ex) {
                RespuestasSeguridad.escribir(response, 503, "AUTENTICACION_NO_DISPONIBLE",
                        "No se pudo validar la sesión. Inténtalo nuevamente.");
                return; // Nunca permitir acceso con una comprobación fallida.
            }
            if (!vigente) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                RespuestasSeguridad.noAutenticado(response);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
