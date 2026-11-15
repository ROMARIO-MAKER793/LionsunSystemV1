package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.ReversionPago;
import org.springframework.data.jpa.repository.*;
import java.util.List;
public interface ReversionPagoRepository extends JpaRepository<ReversionPago,Integer> {
 boolean existsByPagoId(Integer pagoId);
 interface Consulta {
  Integer getPagoId(); Integer getId(); Integer getOperacionId(); Integer getActorId();
  String getActorNombre(); String getMotivo(); java.time.LocalDate getFecha(); java.time.Instant getRegistradoEn();
 }
 @Query("select r.pagoId as pagoId,r.id as id,r.operacionId as operacionId,o.actorId as actorId,u.nombre as actorNombre,o.motivo as motivo,r.fechaEfectiva as fecha,o.registradoEn as registradoEn from ReversionPago r join Operacion o on o.id=r.operacionId join Usuario u on u.id=o.actorId where r.pagoId in :ids")
 List<Consulta> consultarPorPagos(List<Integer> ids);
}
