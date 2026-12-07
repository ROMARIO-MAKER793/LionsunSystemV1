package com.lionsun.configuracion;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Entrega el shell de Angular solo en su espacio de navegación, sin fallback de API o assets. */
@RestController
public class ControladorFrontend {
    private final Resource indice = new ClassPathResource("static/ui/index.html");

    static boolean esRutaPublica(HttpServletRequest request) {
        if (!request.getMethod().equals("GET") && !request.getMethod().equals("HEAD")) return false;
        String ruta = request.getServletPath();
        return ruta.equals("/") || ruta.equals("/login") || ruta.equals("/app")
                || ruta.startsWith("/app/") || ruta.startsWith("/ui/");
    }

    @GetMapping({"/", "/login", "/app", "/app/{*ruta}"})
    public ResponseEntity<Resource> inicio(HttpServletRequest request) {
        // Un archivo inexistente bajo /app tampoco debe responder HTML con estado 200.
        if (request.getRequestURI().contains(".") || !indice.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .cacheControl(CacheControl.noStore()).body(indice);
    }
}
