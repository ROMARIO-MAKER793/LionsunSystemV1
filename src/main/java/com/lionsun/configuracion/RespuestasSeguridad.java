package com.lionsun.configuracion;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Mensajes constantes: nunca serializar excepciones o valores de la solicitud. */
final class RespuestasSeguridad {
    private RespuestasSeguridad() {}

    static void noAutenticado(HttpServletResponse response) throws IOException {
        escribir(response, 401, "NO_AUTENTICADO", "Inicia sesión para continuar.");
    }

    static void escribir(HttpServletResponse response, int status, String codigo, String mensaje) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + mensaje + "\"}");
    }
}
