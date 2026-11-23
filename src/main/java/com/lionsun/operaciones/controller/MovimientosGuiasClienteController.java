package com.lionsun.operaciones.controller;
import com.lionsun.operaciones.dto.MovimientosGuiasClienteResponse;
import com.lionsun.operaciones.service.MovimientosGuiasClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController
@RequiredArgsConstructor
public class MovimientosGuiasClienteController {
    private final MovimientosGuiasClienteService service;
    @GetMapping("/api/admin/clientes/{clienteId}/movimientos-guias")
    public MovimientosGuiasClienteResponse listar(@PathVariable Integer clienteId,
            @RequestParam(required=false) Integer guiaId, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        return service.listar(clienteId,guiaId,page,size);
    }
}
