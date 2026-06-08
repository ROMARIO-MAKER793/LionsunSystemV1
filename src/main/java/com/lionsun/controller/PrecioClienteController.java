package com.lionsun.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.lionsun.dto.request.PrecioClienteCreateRequest;
import com.lionsun.dto.response.PrecioClienteResponse;
import com.lionsun.services.PrecioClienteService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/precios-cliente")
@RequiredArgsConstructor
public class PrecioClienteController {
	
	private final PrecioClienteService precioClienteService;
	
	@PostMapping
	public ResponseEntity<PrecioClienteResponse> asignarPrecio(@RequestBody @Valid 
													PrecioClienteCreateRequest request){
		
		return ResponseEntity.status(HttpStatus.CREATED)
								.body(precioClienteService.asignarPrecioCliente(request));
		
	}

}
