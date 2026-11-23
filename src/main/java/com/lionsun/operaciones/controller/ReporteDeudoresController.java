package com.lionsun.operaciones.controller;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.Orden;
import com.lionsun.operaciones.service.ReporteDeudoresService;
@RestController
@RequiredArgsConstructor
public class ReporteDeudoresController {
    private final ReporteDeudoresService service;
    @GetMapping("/api/admin/reportes/deudores")
    public ReporteDeudoresResponse listar(@RequestParam(required=false) Integer clienteId,
            @RequestParam(defaultValue="ANTIGUEDAD") Orden orden,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.listar(clienteId,orden,page,size);
    }
    @GetMapping("/api/admin/reportes/deudores/{clienteId}/guias")
    public ReporteGuiasPendientesResponse guias(@PathVariable Integer clienteId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.guias(clienteId,page,size);
    }
}
