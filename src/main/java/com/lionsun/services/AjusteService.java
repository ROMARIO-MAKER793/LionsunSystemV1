package com.lionsun.services;

import java.math.BigDecimal;
import java.util.List;
import com.lionsun.entity.Ajuste;

public interface AjusteService {
	
	Ajuste registrarAjuste(Integer clienteId, Integer ventaId, BigDecimal monto , String tipo, String descripcion);
	
	Ajuste obtenerPorId(Integer id);
	
	List<Ajuste> listarAjustes();
	
	List<Ajuste> listarPorCliente(Integer cliendId);
	
	List<Ajuste> litarPorVenta(Integer ventaId);
	
	BigDecimal obtenerTotalAjustesPorCliente(Integer clienteId);
	
	void eliminarAjuste(Integer id);
}
