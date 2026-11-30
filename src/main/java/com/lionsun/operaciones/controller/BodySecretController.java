package com.lionsun.operaciones.controller;

import com.lionsun.operaciones.dto.BodySecretResponse;
import com.lionsun.operaciones.exception.BodySecretNoDisponible;
import com.lionsun.operaciones.service.BodySecretService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class BodySecretController {
    private final BodySecretService servicio;
    @GetMapping("/api/admin/reportes/body-secret")
    public BodySecretResponse consultar() { return servicio.consultar(); }

    @ExceptionHandler(BodySecretNoDisponible.class)
    public ResponseEntity<Map<String, String>> noDisponible(BodySecretNoDisponible e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("codigo", e.codigo(), "mensaje", e.getMessage()));
    }
}
