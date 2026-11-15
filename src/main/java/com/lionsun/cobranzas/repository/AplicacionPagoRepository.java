package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.AplicacionPago;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AplicacionPagoRepository extends JpaRepository<AplicacionPago,Integer> {
 @Query("select a.venta.id as ventaId,sum(a.montoAplicado) as monto from AplicacionPago a where a.venta.cliente.id=:clienteId group by a.venta.id")
 List<Total> totalesPorCliente(@Param("clienteId") Integer clienteId);
 interface Consulta {
  Integer getId(); Integer getPagoId(); Integer getGuiaId(); String getNumero(); java.math.BigDecimal getMonto();
  java.time.LocalDate getFecha(); Integer getOperacionId();
 }
 @Query("select a.id as id,a.pago.id as pagoId,a.venta.id as guiaId,a.venta.numeroGuia as numero,a.montoAplicado as monto,a.fechaAplicacion as fecha,a.operacionId as operacionId from AplicacionPago a where a.pago.id in :ids order by a.pago.id,a.secuencia,a.id")
 java.util.List<Consulta> consultarPorPagos(@Param("ids") java.util.List<Integer> ids);
 boolean existsByVentaId(Integer ventaId);
 interface Total { Integer getVentaId(); BigDecimal getMonto(); }
 @Query("select a.venta.id as ventaId, sum(a.montoAplicado) as monto from AplicacionPago a where a.venta.id in :ids group by a.venta.id")
 List<Total> totalesPorVentas(@Param("ids") List<Integer> ids);
}
