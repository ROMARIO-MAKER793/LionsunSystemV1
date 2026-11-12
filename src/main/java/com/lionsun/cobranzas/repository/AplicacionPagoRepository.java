package com.lionsun.cobranzas.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.cobranzas.entity.AplicacionPago;

public interface AplicacionPagoRepository extends JpaRepository<AplicacionPago, Integer> {
	
	List<AplicacionPago> findByPagoId(Integer pagoId);
	
	List<AplicacionPago> findByVentaId(Integer ventaId);
}
