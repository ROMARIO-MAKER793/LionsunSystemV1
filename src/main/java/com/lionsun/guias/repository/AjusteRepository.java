package com.lionsun.guias.repository;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lionsun.guias.entity.Ajuste;
import com.lionsun.guias.entity.TipoAjuste;

public interface AjusteRepository extends JpaRepository<Ajuste, Integer> {
	
	List<Ajuste> findByClienteId(Integer clienteId);
	
	List<Ajuste> findByVentaId(Integer ventdaId);
	
	List<Ajuste> findByTipo(TipoAjuste tipo);
	
	
	@Query("SELECT COALESCE(SUM(a.monto), 0) " +
		       "FROM Ajuste a " +
		       "WHERE a.cliente.id = :clienteId")
		BigDecimal sumMontoByClienteId(
		        @Param("clienteId") Integer clienteId);

}
