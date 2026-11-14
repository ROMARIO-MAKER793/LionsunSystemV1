package com.lionsun.cobranzas.controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
@RestControllerAdvice(basePackageClasses=CobranzaController.class)
public class ManejadorErroresCobranza {
 @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
 public ResponseEntity<Void> integridad() {return ResponseEntity.internalServerError().build();}
 @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
 public ResponseEntity<Void> version() {return ResponseEntity.status(409).build();}
}