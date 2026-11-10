package com.lionsun.controller;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.request.VentaUpdateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;
import com.lionsun.services.VentaService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class 	VentaController {
	
	private final VentaService ventaService;
	
	//Registrar una nueva venta con sus detalles y calculo automatico de totales
	@PostMapping
	public ResponseEntity<VentaResponse> registrarVenta(@RequestBody VentaCreateRequest request){
		
		return ResponseEntity.ok(ventaService.registrarVenta(request));
	}
	
	// Obtener una venta especifica por su identificador
	@GetMapping("/{id}")
	public ResponseEntity<VentaResponse> obtenerVentaPorId(@PathVariable Integer id){
		
		VentaResponse response = ventaService.obtenerVentaPorId(id);
		
		return ResponseEntity.ok(response);
		
	}
	
	
	// Listar todas las ventas registradas en el sistema
	@GetMapping
	public ResponseEntity<List<VentaResponse>> listarVentas(){
		
		List<VentaResponse> response = ventaService.listarVentas();
		
		return ResponseEntity.ok(response);
	}
	
	// Listar las ventas asociadas a un cliente especifico
	@GetMapping("/cliente/{clienteId}")
	public ResponseEntity<List<VentaResponse>> listarVentasPorCliente(@PathVariable Integer clienteId){
		
		List<VentaResponse> response = ventaService.listarVentasPorCliente(clienteId);
		
		return ResponseEntity.ok(response);
		
	}
	
	//Listar ventas filtradas por estado a la venta
	@GetMapping("/estado/{estado}")
	public ResponseEntity<List<VentaResponse>> listarVentasPorEstadoVenta(@PathVariable EstadoVenta estado){
		
		List<VentaResponse> response = ventaService.listarVentasPorEstadoVenta(estado);
		
		return ResponseEntity.ok(response);
	}
	
	// Listar ventas filtradas por estado de pago
	@GetMapping("/estado-pago/{estadoPago}")
	public ResponseEntity<List<VentaResponse>> listarVentasPorEstadoPago(@PathVariable EstadoPago estadoPago){
		
		List<VentaResponse> response = ventaService.listarVentasPorEstadoPago(estadoPago);
		
		return ResponseEntity.ok(response);
	}
	
	// Listar ventas registradas dentro de un rango de fechas
	@GetMapping("/fecha")
	public ResponseEntity<List<VentaResponse>> listarVentasPorFecha(@RequestParam LocalDateTime inicio , 
																	@RequestParam LocalDateTime fin){
		
		List<VentaResponse> response = ventaService.listarVentasPorFecha(inicio, fin);
		
		return ResponseEntity.ok(response);
	}
	
	// Actualizar una venta en estado borrador y recalcular sus totales
	@PutMapping("/{id}")
	public ResponseEntity<VentaResponse> actualizarVenta(@PathVariable Integer id, 
														 @RequestBody VentaUpdateRequest request ){
		
		VentaResponse response = ventaService.actualizarVenta(id, request);
		
		return ResponseEntity.ok(response);
	}
	
	// Buscar una guia por su numero de Guia y ver sus detalles
	@GetMapping("/guia/{numeroGuia}")
	public ResponseEntity<VentaResponse> obtenerVentaPorNumeroGuia(@PathVariable String numeroGuia){
		
		return ResponseEntity.ok(ventaService.obtenerVentaPorNumeroGuia(numeroGuia));
	}
	
	//Cambiar el estado de borrador a confirmado
	@PatchMapping("/{id}/confirmar")
	public ResponseEntity<VentaResponse> confirmarVenta(
	        @PathVariable Integer id) {

	    return ResponseEntity.ok(
	            ventaService.confirmarVenta(id));
	}
	
	//Cambiar el estado de borrador a cancelado
	@PatchMapping("/{id}/cancelar")
	public ResponseEntity<VentaResponse> cancelarVenta(
	        @PathVariable Integer id) {

	    return ResponseEntity.ok(
	            ventaService.cancelarVenta(id));
	}
	
	
	
	
	
	
}
