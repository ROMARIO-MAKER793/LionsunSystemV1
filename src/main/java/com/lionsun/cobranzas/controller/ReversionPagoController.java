package com.lionsun.cobranzas.controller;
import com.lionsun.cobranzas.dto.RevertirPagoRequest;
import com.lionsun.cobranzas.service.ReversionPagoService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
public class ReversionPagoController {
 private final ReversionPagoService service;
 public ReversionPagoController(ReversionPagoService service) {this.service=service;}
 @PostMapping("/api/admin/pagos/{pagoId}/reversion")
 public ResponseEntity<String> revertir(@PathVariable Integer pagoId,@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body) {
  if(body.size()!=1 || !(body.get("motivo") instanceof String motivo))
   throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST);
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.revertir(pagoId,key,new RevertirPagoRequest(motivo)));
 }
}
