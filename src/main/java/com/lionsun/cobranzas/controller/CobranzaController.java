package com.lionsun.cobranzas.controller;
import com.lionsun.cobranzas.dto.RegistrarCobranzaRequest;
import com.lionsun.cobranzas.service.PagoService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
public class CobranzaController {
 private final PagoService service;
 private final com.lionsun.cobranzas.service.CobranzaConsultaService consultas;
 @GetMapping("/api/clientes/{clienteId}/cobranzas")
 public com.lionsun.cobranzas.dto.PaginaCobranzasResponse listar(@PathVariable Integer clienteId,
     @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return consultas.listar(clienteId,page,size);}
 @GetMapping("/api/cobranzas/{cobranzaId}")
 public com.lionsun.cobranzas.dto.CobranzaConsultaResponse obtener(@PathVariable Integer cobranzaId) {return consultas.obtener(cobranzaId);}
 public CobranzaController(PagoService service,com.lionsun.cobranzas.service.CobranzaConsultaService consultas) {this.service=service;this.consultas=consultas;}
 @PostMapping("/api/cobranzas")
 public ResponseEntity<String> registrar(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody RegistrarCobranzaRequest r) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.registrar(key,r));
 }
}