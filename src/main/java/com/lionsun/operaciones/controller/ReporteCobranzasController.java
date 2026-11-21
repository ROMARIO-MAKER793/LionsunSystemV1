package com.lionsun.operaciones.controller;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import com.lionsun.cobranzas.entity.MetodoPago;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.Agrupacion;
import com.lionsun.operaciones.service.ReporteCobranzasService;

@RestController
@RequiredArgsConstructor
public class ReporteCobranzasController {
    private final ReporteCobranzasService service;
    @GetMapping("/api/admin/reportes/cobranzas")
    public ReporteCobranzasResponse obtener(
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required=false) Integer clienteId, @RequestParam(required=false) MetodoPago metodoPago,
            @RequestParam(required=false) Integer cobradorId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.obtener(desde,hasta,clienteId,metodoPago,cobradorId,page,size);
    }
    @GetMapping("/api/admin/reportes/cobranzas/agrupaciones")
    public ReporteCobranzasAgrupacionesResponse agrupar(
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required=false) Integer clienteId, @RequestParam(required=false) MetodoPago metodoPago,
            @RequestParam(required=false) Integer cobradorId, @RequestParam Agrupacion agruparPor,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.agrupar(desde,hasta,clienteId,metodoPago,cobradorId,agruparPor,page,size);
    }
}
