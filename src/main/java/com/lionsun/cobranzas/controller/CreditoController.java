package com.lionsun.cobranzas.controller;

import com.lionsun.cobranzas.dto.CreditoResponse;
import com.lionsun.cobranzas.dto.MovimientosCreditoResponse;
import com.lionsun.cobranzas.service.CreditoConsultaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clientes/{clienteId}/credito")
public class CreditoController {
    private final CreditoConsultaService service;

    @GetMapping
    public CreditoResponse obtener(@PathVariable Integer clienteId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.obtener(clienteId, page, size);
    }

    @GetMapping("/movimientos")
    public MovimientosCreditoResponse movimientos(@PathVariable Integer clienteId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.movimientos(clienteId, page, size);
    }
}
