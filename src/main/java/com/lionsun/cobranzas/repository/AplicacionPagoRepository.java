package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.AplicacionPago;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AplicacionPagoRepository extends JpaRepository<AplicacionPago,Integer> {
 // Primero agregar compensaciones por aplicación; nunca multiplicar originales por sus hijos.
 String NETOS="select a.venta_id as ventaId,case when min(a.monto_aplicado-coalesce(c.monto,0))<0 then cast(-1 as decimal(19,2)) else sum(a.monto_aplicado-coalesce(c.monto,0)) end as monto from dbo.aplicacion_pago a left join (select aplicacion_id,sum(monto) as monto from dbo.compensacion_aplicacion group by aplicacion_id) c on c.aplicacion_id=a.id ";
 @Query(value=NETOS+"join dbo.venta v on v.id=a.venta_id where v.cliente_id=:clienteId group by a.venta_id",nativeQuery=true)
 List<Total> totalesPorCliente(@Param("clienteId") Integer clienteId);
 interface Consulta {
  Integer getId(); Integer getPagoId(); Integer getGuiaId(); String getNumero(); java.math.BigDecimal getMonto();
  java.time.LocalDate getFecha(); Integer getOperacionId();
 }
 @Query("select a.id as id,a.pago.id as pagoId,a.venta.id as guiaId,a.venta.numeroGuia as numero,a.montoAplicado as monto,a.fechaAplicacion as fecha,a.operacionId as operacionId from AplicacionPago a where a.pago.id in :ids order by a.pago.id,a.secuencia,a.id")
 java.util.List<Consulta> consultarPorPagos(@Param("ids") java.util.List<Integer> ids);
 boolean existsByVentaId(Integer ventaId);
 interface Total { Integer getVentaId(); BigDecimal getMonto(); }
 @Query(value=NETOS+"where a.venta_id in :ids group by a.venta_id",nativeQuery=true)
 List<Total> totalesPorVentas(@Param("ids") List<Integer> ids);
}
