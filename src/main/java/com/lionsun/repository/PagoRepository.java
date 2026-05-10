package com.lionsun.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.Pago;

public interface PagoRepository extends JpaRepository<Pago, Integer> {
	
	Optional<Pago> findByCodigoUnico(String codigoUnico);
	
	boolean existsByCodigoUnico(String codigoUnico);
	
	List<Pago> findByFechaPagoBetween(LocalDateTime inicio, LocalDateTime fin);
	
	List<Pago> findByClienteId(Integer clienteId);

}
