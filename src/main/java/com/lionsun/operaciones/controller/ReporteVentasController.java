package com.lionsun.operaciones.controller;

import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import com.lionsun.operaciones.dto.ReporteVentasResponse;
import com.lionsun.operaciones.dto.ReporteVentasResponse.*;
import com.lionsun.operaciones.dto.ReporteVentasAgrupacionesResponse;
import com.lionsun.operaciones.service.ReporteVentasService;

@RestController
@RequiredArgsConstructor
public class ReporteVentasController {
    private final ReporteVentasService service;

    @GetMapping("/api/admin/reportes/ventas")
    public ReporteVentasResponse obtener(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer vendedorId,
            @RequestParam(required = false) Integer clienteId,
            @RequestParam(defaultValue = "ENTREGA") Perspectiva perspectiva,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.obtener(desde, hasta, vendedorId, clienteId, perspectiva, page, size);
    }

    @GetMapping("/api/admin/reportes/ventas/agrupaciones")
    public ReporteVentasAgrupacionesResponse agrupar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer vendedorId,
            @RequestParam(required = false) Integer clienteId,
            @RequestParam Agrupacion agruparPor,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.agrupar(desde, hasta, vendedorId, clienteId, agruparPor, page, size);
    }
}
