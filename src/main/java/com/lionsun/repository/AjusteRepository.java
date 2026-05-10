package com.lionsun.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.Ajuste;
import com.lionsun.enums.TipoAjuste;

public interface AjusteRepository extends JpaRepository<Ajuste, Integer> {
	
	List<Ajuste> findByClienteId(Integer clienteId);
	
	List<Ajuste> findByVentaId(Integer ventdaId);
	
	List<Ajuste> findByTipo(TipoAjuste tipo);
	

}
