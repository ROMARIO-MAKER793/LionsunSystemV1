package com.lionsun.exception;

import com.lionsun.compartido.exception.ExcepcionNegocio;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
	
	
	 /*
    ========================================
    MANEJO DE EXCEPCIONES GLOBALES
    ========================================
    */
	
	@ExceptionHandler(ExcepcionNegocio.class)
	public ResponseEntity<Map<String, Object>> handleBusinessException(ExcepcionNegocio ex){
		
		Map<String, Object> errorResponse = Map.of("timestamp", LocalDateTime.now(),
													"message","Ocurrió un error interno en el servidor", "status",
													HttpStatus.INTERNAL_SERVER_ERROR.value());
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
							 .body(errorResponse);
		
	}
	
	
	 /*
    ========================================
    MANEJO DE EXCEPCIONES GENERALES
    ========================================
    */

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneralException(
            Exception ex) {

        Map<String, Object> errorResponse = Map.of(
                "timestamp", LocalDateTime.now(),
                "message", "Ocurrió un error interno en el servidor",
                "status", HttpStatus.INTERNAL_SERVER_ERROR.value()
        );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse);
    }
}
