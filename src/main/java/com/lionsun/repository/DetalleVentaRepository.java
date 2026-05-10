package com.lionsun.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.DetalleVenta;

public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {
	
	List<DetalleVenta> findByVentaId(Integer ventaId);
	
	List<DetalleVenta> findByProductoId(Integer productoId);

}
