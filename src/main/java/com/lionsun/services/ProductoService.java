package com.lionsun.services;

import java.util.List;
import com.lionsun.entity.Producto;
import com.lionsun.enums.CategoriaProducto;
import com.lionsun.enums.TipoProducto;

public interface ProductoService {
	
	Producto regitrarProducto(Producto producto);
	
	Producto actualizarProducto(Integer id, Producto producto);
	
	Producto obtenerProductoPorId(Integer id);
	
	Producto obtenerProductoPorCodigo(String codigo);
	
	List<Producto> listarProductos();
	
	List<Producto> listarProductosActivos();
	
	List<Producto> buscarProductosPorNombre(String nombre);
	
	List<Producto> listarPorTipo(TipoProducto tipo);
	
	List<Producto> listarPorCategoria(CategoriaProducto categoria);
	
	void desactivarProducto(Integer id);
	
	void activarProducto(Integer id);
	

}
