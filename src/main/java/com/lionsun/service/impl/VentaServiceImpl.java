package com.lionsun.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.lionsun.dto.request.DetalleVentaCreateRequest;
import com.lionsun.dto.request.VentaCreateRequest;
import com.lionsun.dto.request.VentaUpdateRequest;
import com.lionsun.dto.response.VentaResponse;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.entity.DetalleVenta;
import com.lionsun.entity.PrecioCliente;
import com.lionsun.entity.Producto;
import com.lionsun.identidad.entity.Usuario;
import com.lionsun.entity.Venta;
import com.lionsun.enums.EstadoPago;
import com.lionsun.enums.EstadoVenta;
import com.lionsun.exception.BusinessException;
import com.lionsun.exception.ClienteNotFoundException;
import com.lionsun.exception.ProductoNotFoundException;
import com.lionsun.exception.UsuarioNotFoundException;
import com.lionsun.exception.VentaNotFoundException;
import com.lionsun.mapper.VentaMapper;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.repository.DetalleVentaRepository;
import com.lionsun.repository.PrecioClienteRepository;
import com.lionsun.repository.ProductoRepository;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.repository.VentaRepository;
import com.lionsun.services.VentaService;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class VentaServiceImpl implements VentaService {
	
	private final ClienteRepository clienteRepository;
	
	private final UsuarioRepository usuarioRepository;
	
	private final VentaRepository ventaRepository;
	
	private final ProductoRepository productoRepository;
	
	private final DetalleVentaRepository detalleVentaRepository;
	
	private final PrecioClienteRepository precioClienteRepository;

	private final VentaMapper ventaMapper;
	
	@Override
	@Transactional
	public VentaResponse registrarVenta(VentaCreateRequest request) {

	    /*
	    ==========================================
	    1. VALIDAR CLIENTE Y USUARIO
	    ==========================================
	    */

	    Cliente cliente = clienteRepository.findById(request.getClienteId())
	            .orElseThrow(() ->
	                    new ClienteNotFoundException("Cliente no encontrado"));

	    Usuario usuario = usuarioRepository.findById(request.getUsuarioId())
	            .orElseThrow(() ->
	                    new UsuarioNotFoundException("Usuario no encontrado"));
	    
	    
	    // Validar que no exista una venta con el mismo número de guía
	    if (ventaRepository.existsByNumeroGuia(request.getNumeroGuia())) {
	        throw new VentaNotFoundException(
	                "Ya existe una venta con el número de guía: "
	                        + request.getNumeroGuia());
	    }
	    

	    /*
	    ==========================================
	    2. VALIDAR DETALLES
	    ==========================================
	    */

	    if (request.getDetalles() == null || request.getDetalles().isEmpty()) {
	        throw new BusinessException("La venta debe tener al menos un producto");
	    }

	    /*
	    ==========================================
	    3. CREAR VENTA BORRADOR
	    ==========================================
	    */

	    Venta venta = Venta.builder()
	            .numeroGuia(request.getNumeroGuia())
	            .cliente(cliente)
	            .usuario(usuario)
	            .estado(EstadoVenta.BORRADOR)
	            .estadoPago(EstadoPago.PENDIENTE)
	            .fechaOperacion(LocalDateTime.now())
	            .editableHasta(LocalDateTime.now().plusHours(24))
	            .total(BigDecimal.ZERO)
	            .totalPagado(BigDecimal.ZERO)
	            .build();

	    venta = ventaRepository.save(venta);

	    /*
	    ==========================================
	    4. REGISTRAR DETALLES Y CALCULAR TOTAL
	    ==========================================
	    */

	    BigDecimal totalVenta = BigDecimal.ZERO;
	    
	    List<DetalleVenta> detallesVenta = new ArrayList<>();

	    for (DetalleVentaCreateRequest detalleRequest : request.getDetalles()) {

	        Producto producto = productoRepository.findById(detalleRequest.getProductoId())
	                .orElseThrow(() ->
	                        new ProductoNotFoundException("Producto no encontrado"));

	        PrecioCliente precioCliente = precioClienteRepository
	                .findByClienteIdAndProductoId(
	                        cliente.getId(),
	                        producto.getId())
	                .orElseThrow(() ->
	                        new BusinessException(
	                                "No existe precio configurado para el cliente "
	                                        + cliente.getNombre()
	                                        + " y producto "
	                                        + producto.getNombre()));

	        BigDecimal precioUnitario = precioCliente.getPrecio();

	        BigDecimal subtotal = precioUnitario.multiply(
	                BigDecimal.valueOf(detalleRequest.getCantidad()));

	        DetalleVenta detalle = DetalleVenta.builder()
	                .venta(venta)
	                .producto(producto)
	                .cantidad(detalleRequest.getCantidad())
	                .precioUnitario(precioUnitario)
	                .subtotal(subtotal)
	                .build();

	        detalleVentaRepository.save(detalle);
	        detallesVenta.add(detalle);

	        totalVenta = totalVenta.add(subtotal);
	    }

	    /*
	    ==========================================
	    5. ACTUALIZAR TOTAL DE LA VENTA
	    ==========================================
	    */

	    venta.setTotal(totalVenta);
	    
	    venta.setDetalles(detallesVenta);

	    venta = ventaRepository.save(venta);
	    
	    

	    /*
	    ==========================================
	    6. RETORNAR RESPONSE
	    ==========================================
	    */

	    return ventaMapper.toResponse(venta);
	}

	@Override
	@Transactional(readOnly = true)
	public VentaResponse obtenerVentaPorId(Integer id) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE LA VENTA
	    ========================================
	    */

	    Venta venta = ventaRepository.findById(id)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "Venta no encontrada con id: " + id));

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return ventaMapper.toResponse(venta);
	}

	@Override
	@Transactional(readOnly = true)
	public VentaResponse obtenerVentaPorNumeroGuia(String numeroGuia) {

	    /*
	    ========================================
	    VALIDAR EXISTENCIA DE LA VENTA
	    ========================================
	    */

	    Venta venta = ventaRepository.findByNumeroGuia(numeroGuia)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "Venta no encontrada con número de guía: "
	                                    + numeroGuia));

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return ventaMapper.toResponse(venta);
	}

	@Override
	@Transactional(readOnly = true)
	public List<VentaResponse> listarVentas() {

	    /*
	    ========================================
	    OBTENER TODAS LAS VENTAS
	    ========================================
	    */

	    List<Venta> ventas = ventaRepository.findAll();

	    /*
	    ========================================
	    CONVERTIR A RESPONSE
	    ========================================
	    */

	    return ventas.stream()
	            .map(ventaMapper::toResponse)
	            .toList();
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<VentaResponse> listarVentasPorCliente(Integer clienteId) {

	    /*
	    ========================================
	    VALIDAR CLIENTE
	    ========================================
	    */

	    clienteRepository.findById(clienteId)
	            .orElseThrow(() ->
	                    new ClienteNotFoundException(
	                            "Cliente no encontrado con id: "
	                                    + clienteId));

	    /*
	    ========================================
	    OBTENER VENTAS DEL CLIENTE
	    ========================================
	    */

	    List<Venta> ventas =
	            ventaRepository.findByClienteId(clienteId);

	    /*
	    ========================================
	    CONVERTIR A RESPONSE
	    ========================================
	    */

	    return ventas.stream()
	            .map(ventaMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<VentaResponse> listarVentasPorEstadoVenta(
	        EstadoVenta estado) {

	    /*
	    ========================================
	    OBTENER VENTAS POR ESTADO
	    ========================================
	    */

	    List<Venta> ventas =
	            ventaRepository.findByEstado(estado);

	    /*
	    ========================================
	    CONVERTIR A RESPONSE
	    ========================================
	    */

	    return ventas.stream()
	            .map(ventaMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<VentaResponse> listarVentasPorEstadoPago(
	        EstadoPago estadoPago) {

	    /*
	    ========================================
	    OBTENER VENTAS POR ESTADO DE PAGO
	    ========================================
	    */

	    List<Venta> ventas =
	            ventaRepository.findByEstadoPago(estadoPago);

	    /*
	    ========================================
	    CONVERTIR A RESPONSE
	    ========================================
	    */

	    return ventas.stream()
	            .map(ventaMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<VentaResponse> listarVentasPorFecha(
	        LocalDateTime fechaInicio,
	        LocalDateTime fechaFin) {

	   

	    /*
	    ========================================
	    OBTENER VENTAS DEL RANGO
	    ========================================
	    */

	    List<Venta> ventas =
	            ventaRepository.findByFechaOperacionBetween(
	                    fechaInicio,
	                    fechaFin);

	    /*
	    ========================================
	    CONVERTIR A RESPONSE
	    ========================================
	    */

	    return ventas.stream()
	            .map(ventaMapper::toResponse)
	            .toList();
	}

	@Override
	@Transactional
	public VentaResponse actualizarEstadoVenta(
	        Integer ventaId,
	        EstadoVenta estado) {

	    /*
	    ========================================
	    BUSCAR VENTA
	    ========================================
	    */

	    Venta venta = ventaRepository.findById(ventaId)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "Venta no encontrada con id: "
	                                    + ventaId));

	    /*
	    ========================================
	    VALIDAR TRANSICIONES
	    ========================================
	    */

	    if (venta.getEstado() == EstadoVenta.CANCELADA) {

	        throw new BusinessException(
	                "Una venta cancelada no puede modificarse");
	    }

	    if (venta.getEstado() == EstadoVenta.CONFIRMADA
	            && estado == EstadoVenta.CANCELADA) {

	        throw new BusinessException(
	                "No se puede cancelar una venta confirmada");
	    }

	    if (venta.getEstado() == EstadoVenta.CONFIRMADA
	            && estado == EstadoVenta.BORRADOR) {

	        throw new BusinessException(
	                "No se puede regresar una venta confirmada a borrador");
	    }

	    /*
	    ========================================
	    ACTUALIZAR ESTADO
	    ========================================
	    */

	    venta.setEstado(estado);

	    /*
	    ========================================
	    GUARDAR CAMBIOS
	    ========================================
	    */

	    Venta ventaActualizada =
	            ventaRepository.save(venta);

	    /*
	    ========================================
	    RETORNAR RESPONSE
	    ========================================
	    */

	    return ventaMapper.toResponse(
	            ventaActualizada);
	}
	
	@Override
	@Transactional
	public VentaResponse actualizarVenta(
	        Integer ventaId,
	        VentaUpdateRequest request) {

	    /*
	     * ========================================
	     * 1. Buscar venta
	     * ========================================
	     */
	    Venta venta = ventaRepository.findById(ventaId)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "No existe la venta con id: " + ventaId));

	    /*
	     * ========================================
	     * 2. Solo BORRADOR puede editarse
	     * ========================================
	     */
	    if (venta.getEstado() != EstadoVenta.BORRADOR) {

	        throw new BusinessException(
	                "Solo se pueden editar ventas en estado BORRADOR");
	    }

	    /*
	     * ========================================
	     * 3. Validar numero de guia
	     * ========================================
	     */
	    if (request.getNumeroGuia() != null
	            && !request.getNumeroGuia().equals(venta.getNumeroGuia())
	            && ventaRepository.existsByNumeroGuia(request.getNumeroGuia())) {

	        throw new BusinessException(
	                "Ya existe una venta con la guía "
	                        + request.getNumeroGuia());
	    }

	    /*
	     * ========================================
	     * 4. Actualizar cliente
	     * ========================================
	     */
	    if (request.getClienteId() != null
	            && !request.getClienteId().equals(
	                    venta.getCliente().getId())) {

	        Cliente cliente = clienteRepository.findById(
	                request.getClienteId())
	                .orElseThrow(() ->
	                        new ClienteNotFoundException(
	                                "Cliente no encontrado"));

	        venta.setCliente(cliente);
	    }

	    /*
	     * ========================================
	     * 5. Actualizar datos simples
	     * ========================================
	     */
	    ventaMapper.updateEntity(request, venta);

	    /*
	     * ========================================
	     * 6. Actualizar detalles (solo si llegaron)
	     * ========================================
	     */
	    if (request.getDetalles() != null
	            && !request.getDetalles().isEmpty()) {

	        detalleVentaRepository.deleteAll(
	                venta.getDetalles());

	        venta.getDetalles().clear();

	        BigDecimal totalVenta = BigDecimal.ZERO;

	        List<DetalleVenta> nuevosDetalles = new ArrayList<>();

	        for (DetalleVentaCreateRequest detalleRequest
	                : request.getDetalles()) {

	            Producto producto = productoRepository.findById(
	                    detalleRequest.getProductoId())
	                    .orElseThrow(() ->
	                            new ProductoNotFoundException(
	                                    "Producto no encontrado"));

	            BigDecimal precioUnitario =
	                    precioClienteRepository
	                            .findByClienteIdAndProductoId(
	                                    venta.getCliente().getId(),
	                                    producto.getId())
	                            .map(PrecioCliente::getPrecio)
	                            .orElse(producto.getPrecioBase());

	            BigDecimal subtotal =
	                    precioUnitario.multiply(
	                            BigDecimal.valueOf(
	                                    detalleRequest.getCantidad()));

	            DetalleVenta detalle = DetalleVenta.builder()
	                    .venta(venta)
	                    .producto(producto)
	                    .cantidad(detalleRequest.getCantidad())
	                    .precioUnitario(precioUnitario)
	                    .subtotal(subtotal)
	                    .build();

	            nuevosDetalles.add(detalle);

	            totalVenta = totalVenta.add(subtotal);
	        }

	        detalleVentaRepository.saveAll(
	                nuevosDetalles);

	        venta.setDetalles(nuevosDetalles);
	        venta.setTotal(totalVenta);
	    }

	    /*
	     * ========================================
	     * 10. Guardar venta
	     * ========================================
	     */
	    Venta ventaActualizada =
	            ventaRepository.save(venta);

	    /*
	     * ========================================
	     * 11. Respuesta
	     * ========================================
	     */
	    return ventaMapper.toResponse(
	            ventaActualizada);
	}
	
	
	@Override
	@Transactional
	public VentaResponse actualizarEstadoPago(
	        Integer ventaId,
	        EstadoPago estadoPago) {

	    /*
	     * ========================================
	     * 1. Buscar venta
	     * ========================================
	     */
	    Venta venta = ventaRepository.findById(ventaId)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "No existe la venta con id: " + ventaId));

	    /*
	     * ========================================
	     * 2. Actualizar estado de pago
	     * ========================================
	     */
	    venta.setEstadoPago(estadoPago);

	    /*
	     * ========================================
	     * 3. Guardar cambios
	     * ========================================
	     */
	    Venta ventaActualizada =
	            ventaRepository.save(venta);

	    /*
	     * ========================================
	     * 4. Retornar respuesta
	     * ========================================
	     */
	    return ventaMapper.toResponse(
	            ventaActualizada);
	}
	
	
	//Metodo que no se usara para esta v1
	@Override
	@Transactional
	public void anularVenta(Integer ventaId) {

	    /*
	     * ========================================
	     * 1. Buscar venta
	     * ========================================
	     */
	    Venta venta = ventaRepository.findById(ventaId)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "No existe la venta con id: " + ventaId));

	    /*
	     * ========================================
	     * 2. Validar estado
	     * ========================================
	     */
	    if (venta.getEstado() != EstadoVenta.BORRADOR) {

	        throw new BusinessException(
	                "Solo se pueden anular ventas en estado BORRADOR");
	    }

	    /*
	     * ========================================
	     * 3. Marcar como cancelada
	     * ========================================
	     */
	    venta.setEstado(EstadoVenta.CANCELADA);

	    /*
	     * ========================================
	     * 4. Guardar cambios
	     * ========================================
	     */
	    ventaRepository.save(venta);
	}

	@Override
	public VentaResponse confirmarVenta(Integer ventaId) {
		
		  Venta venta = ventaRepository.findById(ventaId)
		            .orElseThrow(() ->
		                    new VentaNotFoundException(
		                            "No existe la venta con id: " + ventaId));

		    if (venta.getEstado() != EstadoVenta.BORRADOR) {

		        throw new BusinessException(
		                "Solo se pueden confirmar ventas en BORRADOR");
		    }

		    venta.setEstado(EstadoVenta.CONFIRMADA);

		    venta = ventaRepository.save(venta);

		    return ventaMapper.toResponse(venta);
	}

	@Override
	public VentaResponse cancelarVenta(Integer ventaId) {
		
		Venta venta = ventaRepository.findById(ventaId)
	            .orElseThrow(() ->
	                    new VentaNotFoundException(
	                            "No existe la venta con id: " + ventaId));

	    if (venta.getEstado() != EstadoVenta.BORRADOR) {

	        throw new BusinessException(
	                "Solo se pueden cancelar ventas en BORRADOR");
	    }

	    venta.setEstado(EstadoVenta.CANCELADA);

	    venta = ventaRepository.save(venta);

	    return ventaMapper.toResponse(venta);
	}
	

}
