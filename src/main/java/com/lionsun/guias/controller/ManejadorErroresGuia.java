package com.lionsun.guias.controller;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice(basePackageClasses=GuiaController.class)
public class ManejadorErroresGuia {
 @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
 public ResponseEntity<Void> versionDesactualizada() {return ResponseEntity.status(HttpStatus.CONFLICT).build();}
 @ExceptionHandler(DataIntegrityViolationException.class)
 public ResponseEntity<Void> conflicto(DataIntegrityViolationException exception) {
  for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
   if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
       && ("uq_venta_numero".equals(violation.getConstraintName())
          || "uq_venta_fila_apertura".equals(violation.getConstraintName()))) {
    var sql = violation.getSQLException();
    if (sql != null && (sql.getErrorCode() == 2627 || sql.getErrorCode() == 2601)
        && "23000".equals(sql.getSQLState())) {
     return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
   }
  }
  // No devolver ni registrar la excepción, SQL o parámetros del fallo interno.
  return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
 }
}
