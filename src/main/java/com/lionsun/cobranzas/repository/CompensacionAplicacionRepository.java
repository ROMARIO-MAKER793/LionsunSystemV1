package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.CompensacionAplicacion;
import org.springframework.data.jpa.repository.*;
public interface CompensacionAplicacionRepository extends JpaRepository<CompensacionAplicacion,Integer> {
 interface TotalFinanciero {
  Integer getAplicacionId(); java.math.BigDecimal getMonto();
 }
 @Query("select c.aplicacionId as aplicacionId,sum(c.monto) as monto from CompensacionAplicacion c where c.aplicacionId in (select a.id from AplicacionPago a where a.pago.id=:pagoId) group by c.aplicacionId")
 java.util.List<TotalFinanciero> compensadoPorPago(@org.springframework.data.repository.query.Param("pagoId") Integer pagoId);
 interface Consulta {
  Integer getId(); Integer getAplicacionId(); java.math.BigDecimal getMonto();
  Integer getOperacionId(); Integer getActorId(); java.time.LocalDate getFecha(); java.time.Instant getRegistradoEn();
 }
 @Query("select c.id as id,c.aplicacionId as aplicacionId,c.monto as monto,c.operacionId as operacionId,o.actorId as actorId,c.fechaEfectiva as fecha,o.registradoEn as registradoEn from CompensacionAplicacion c join Operacion o on o.id=c.operacionId where c.aplicacionId in (select a.id from AplicacionPago a where a.pago.id in :ids) order by o.registradoEn,o.id,c.id")
 java.util.List<Consulta> consultarPorPagos(java.util.List<Integer> ids);
 @Query("select count(c) from CompensacionAplicacion c where c.aplicacionId in (select a.id from AplicacionPago a where a.pago.id=:pagoId)")
 long contarPorPago(Integer pagoId);
}
