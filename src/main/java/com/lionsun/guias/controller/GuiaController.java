package com.lionsun.guias.controller;
import com.lionsun.guias.dto.RegistrarGuiaRequest;
import com.lionsun.guias.service.GuiaService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/guias")
public class GuiaController {
 private final GuiaService service;
 public GuiaController(GuiaService service) {this.service=service;}
 @PostMapping
 public ResponseEntity<String> registrar(@RequestHeader("Idempotency-Key") String key,
    @Valid @RequestBody RegistrarGuiaRequest request) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.registrar(key,request));
 }
 @GetMapping("/{id}")
 public com.lionsun.guias.dto.GuiaResponse obtener(@PathVariable Integer id) {
  return service.obtener(id);
 }
 @GetMapping
 public com.lionsun.guias.dto.GuiaResponse buscarPorNumero(@RequestParam String numero) {
  return service.buscarPorNumero(numero);
 }
}
