package com.lionsun.guias.controller;
import com.lionsun.guias.dto.RegistrarGuiaRequest;
import com.lionsun.guias.dto.RegistrarAperturaHistoricaRequest;
import com.lionsun.guias.service.GuiaService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
public class GuiaController {
 private final GuiaService service;
 @PatchMapping("/api/guias/{id}/importe")
 public ResponseEntity<String> corregirImporte(@PathVariable Integer id,@RequestHeader("Idempotency-Key") String key,
     @Valid @RequestBody com.lionsun.guias.dto.CorregirImporteGuiaRequest request) {
  return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(service.corregirImporte(id,key,request));
 }
 @PatchMapping("/api/guias/{id}")
 public ResponseEntity<String> corregir(@PathVariable Integer id,@RequestHeader("Idempotency-Key") String key,
     @Valid @RequestBody com.lionsun.guias.dto.CorregirGuiaBasicaRequest request) {
  return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(service.corregir(id,key,request));
 }
 public GuiaController(GuiaService service) {this.service=service;}
 @GetMapping("/api/admin/guias/apertura-historica")
 public GuiaService.LoteApertura loteApertura() {
  return service.loteApertura();
 }
 @PostMapping("/api/admin/guias/apertura-historica")
 public ResponseEntity<String> registrarApertura(@RequestHeader("Idempotency-Key") String key,
     @Valid @RequestBody RegistrarAperturaHistoricaRequest request) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.registrarApertura(key,request));
 }
 @PostMapping("/api/guias")
 public ResponseEntity<String> registrar(@RequestHeader("Idempotency-Key") String key,
    @Valid @RequestBody RegistrarGuiaRequest request) {
  return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(service.registrar(key,request));
 }
 @GetMapping("/api/guias/{id}")
 public com.lionsun.guias.dto.GuiaResponse obtener(@PathVariable Integer id) {
  return service.obtener(id);
 }
 @GetMapping("/api/guias")
 public com.lionsun.guias.dto.GuiaResponse buscarPorNumero(@RequestParam String numero) {
  return service.buscarPorNumero(numero);
 }
 @GetMapping("/api/clientes/{clienteId}/guias")
 public com.lionsun.guias.dto.PaginaGuiasResponse listarPorCliente(@PathVariable Integer clienteId,
   @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
  return service.listarPorCliente(clienteId,page,size);
 }
}
