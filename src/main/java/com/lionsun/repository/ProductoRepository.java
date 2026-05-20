package com.lionsun.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.lionsun.entity.Producto;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.ProcesoProducto;
import com.lionsun.enums.TipoProducto;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {
	
	Optional<Producto> findByCodigo(String codigo);
	
	boolean existsByCodigo(String codigo);
	
	List<Producto> findByActivoTrue();
	
	List<Producto> findByTipo(TipoProducto tipo);
	
	List<Producto> findByCategoria(CategoriaProducto categoria);
	
	List<Producto> findByProceso(ProcesoProducto proceso);
	
	List<Producto> findByNombreContainingIgnoreCase(String nombre);

}
