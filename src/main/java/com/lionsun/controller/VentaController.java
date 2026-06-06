package com.lionsun.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.services.VentaService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {
	
	private final VentaService ventaService;
	
	//EndPoint para registrar una venta
	@PostMapping
	public ResponseEntity<VentaResponse> registrarVenta(@RequestBody VentaCreateRequest request){
		
		return ResponseEntity.ok(ventaService.registrarVenta(request));
	}
}
