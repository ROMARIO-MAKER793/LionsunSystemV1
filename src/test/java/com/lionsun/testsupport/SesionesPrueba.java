package com.lionsun.testsupport;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

/** Clientes HTTP de sesión por identidad, solo para servidores efímeros de integración. */
public final class SesionesPrueba {
    private final Map<String,CookieManager> sesiones = new HashMap<>();
    private final JsonMapper json = JsonMapper.builder().build();

    public synchronized String cookie(String origen, String usuario, String password) throws Exception {
        URI uri = URI.create(origen);
        if (!uri.getHost().equals("127.0.0.1") || uri.getPort() <= 0
                || uri.getPort() == 8484 || uri.getPort() == 4200 || uri.getPort() == 11433)
            throw new IllegalArgumentException("Solo HTTP efímero de pruebas");
        String clave = origen + "\0" + usuario + "\0" + password;
        CookieManager cookies = sesiones.get(clave);
        if (cookies == null) {
            cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            var cliente = HttpClient.newBuilder().cookieHandler(cookies).build();
            var token = cliente.send(HttpRequest.newBuilder(uri.resolve("/api/auth/csrf")).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (token.statusCode() != 200) throw new IllegalStateException("CSRF de prueba no disponible");
            var nodo = json.readTree(token.body());
            if (usuario != null) {
                String cuerpo = "username=" + URLEncoder.encode(usuario, StandardCharsets.UTF_8)
                        + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);
                var login = cliente.send(HttpRequest.newBuilder(uri.resolve("/api/auth/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header(nodo.get("headerName").asText(), nodo.get("token").asText())
                        .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
                if (login.statusCode() != 204 && login.statusCode() != 401)
                    throw new IllegalStateException("Contrato login de prueba inesperado: " + login.statusCode());
                // Un login rechazado también puede borrar la cookie CSRF anterior.
                var renovado = cliente.send(HttpRequest.newBuilder(uri.resolve("/api/auth/csrf")).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (renovado.statusCode() != 200) throw new IllegalStateException("CSRF posterior al login no disponible");
            }
            sesiones.put(clave, cookies);
        }
        return cookies.getCookieStore().get(uri).stream().filter(c -> !c.hasExpired())
                .map(c -> c.getName() + "=" + c.getValue()).collect(Collectors.joining("; "));
    }
}
