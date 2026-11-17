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
    private final com.lionsun.cobranzas.service.AplicacionCreditoService aplicaciones;

    @PostMapping("/aplicaciones")
    public org.springframework.http.ResponseEntity<String> aplicar(@PathVariable Integer clienteId,
            @RequestHeader("Idempotency-Key") String clave,
            @jakarta.validation.Valid @RequestBody com.lionsun.cobranzas.dto.AplicarCreditoRequest request) {
        return org.springframework.http.ResponseEntity.status(201).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(aplicaciones.aplicar(clienteId,clave,request));
    }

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
