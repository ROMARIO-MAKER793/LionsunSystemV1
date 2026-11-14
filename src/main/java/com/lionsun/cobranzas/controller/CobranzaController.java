package com.lionsun.cobranzas.controller;
import com.lionsun.cobranzas.dto.RegistrarCobranzaRequest;
import com.lionsun.cobranzas.service.PagoService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
public class CobranzaController {
 private final PagoService service;
 public CobranzaController(PagoService service) {this.service=service;}
 @PostMapping("/api/cobranzas")
 public ResponseEntity<String> registrar(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody RegistrarCobranzaRequest r) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.registrar(key,r));
 }
}