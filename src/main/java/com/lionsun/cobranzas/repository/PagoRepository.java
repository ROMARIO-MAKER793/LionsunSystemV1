package com.lionsun.cobranzas.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lionsun.cobranzas.entity.Pago;

public interface PagoRepository extends JpaRepository<Pago, Integer> {
	
	Optional<Pago> findByCodigoUnico(String codigoUnico);
	
	boolean existsByCodigoUnico(String codigoUnico);
	
	List<Pago> findByFechaPagoBetween(LocalDateTime inicio, LocalDateTime fin);
	
	List<Pago> findByClienteId(Integer clienteId);
	
	@Query("SELECT COALESCE(SUM(p.monto), 0) FROM Pago p WHERE p.cliente.id = :clienteId")
	BigDecimal sumMontoByClienteId(@Param("clienteId") Integer clienteId);

}
