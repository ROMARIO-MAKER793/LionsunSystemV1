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
    @GetMapping(value="/api/admin/reportes/cobranzas/exportacion",produces="text/csv;charset=UTF-8")
    public org.springframework.http.ResponseEntity<byte[]> exportar(
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required=false) Integer clienteId, @RequestParam(required=false) MetodoPago metodoPago,
            @RequestParam(required=false) Integer cobradorId) {
        var csv=service.exportar(desde,hasta,clienteId,metodoPago,cobradorId);
        return org.springframework.http.ResponseEntity.ok().header("Content-Disposition","attachment; filename=\"cobranzas-"+desde+"-"+hasta+".csv\"")
            .header("Cache-Control","no-store").header("X-Export-Rows",Integer.toString(csv.filas())).contentLength(csv.contenido().length).body(csv.contenido());
    }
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
