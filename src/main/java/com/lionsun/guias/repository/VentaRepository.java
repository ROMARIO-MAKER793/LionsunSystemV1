package com.lionsun.guias.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.guias.entity.Venta;
import com.lionsun.guias.entity.EstadoPago;
import com.lionsun.guias.entity.EstadoVenta;

public interface VentaRepository extends JpaRepository<Venta, Integer>{
	
	Optional<Venta> findByNumeroGuia(String numeroGuia);
	
	boolean existsByNumeroGuia(String numeroGuia);
	
	List<Venta> findByEstado(EstadoVenta estado);
	
	List<Venta> findByEstadoPago(EstadoPago estadoPago);
	
	List<Venta> findByFechaOperacionBetween(LocalDateTime inicio, LocalDateTime fin);
	
	List<Venta> findByClienteId(Integer clienteId);

}
