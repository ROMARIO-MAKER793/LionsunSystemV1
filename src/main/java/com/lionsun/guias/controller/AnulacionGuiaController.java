package com.lionsun.guias.controller;
import com.lionsun.guias.service.AnulacionGuiaService;
import com.lionsun.guias.dto.AnularGuiaRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequiredArgsConstructor
public class AnulacionGuiaController {
 private final AnulacionGuiaService service;
 @PostMapping("/api/admin/guias/{guiaId}/anulacion")
 public ResponseEntity<String> anular(@PathVariable Integer guiaId,@RequestHeader("Idempotency-Key") String clave,@Valid @RequestBody AnularGuiaRequest request) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.anular(guiaId,clave,request));
 }
}
