package com.lionsun.services;

import java.util.List;
import com.lionsun.dto.request.DetalleVentaUpdateRequest;
import com.lionsun.dto.response.DetalleVentaResponse;

public interface DetalleVentaService {

  
    DetalleVentaResponse obtenerDetallePorId(Integer id);

    List<DetalleVentaResponse> listarPorVenta(Integer ventaId);

    List<DetalleVentaResponse> listarPorProducto(
            Integer productoId);

    DetalleVentaResponse actualizarCantidad(Integer id,DetalleVentaUpdateRequest request);

}