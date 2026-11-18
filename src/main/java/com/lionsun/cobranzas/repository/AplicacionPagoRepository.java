package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.AplicacionPago;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AplicacionPagoRepository extends JpaRepository<AplicacionPago,Integer> {
 interface ParaCorreccion {
  Integer getId(); Integer getPagoId(); Integer getClienteId(); Integer getOperacionId(); Integer getSecuencia();
  BigDecimal getMonto(); BigDecimal getCompensado(); java.time.LocalDate getFecha();
 }
 @Query(value="""
  SELECT a.id,a.pago_id pagoId,co.cliente_id clienteId,a.operacion_id operacionId,a.secuencia,
   a.monto_aplicado monto,a.fecha_aplicacion fecha,
   COALESCE((SELECT SUM(c.monto) FROM dbo.compensacion_aplicacion c WHERE c.aplicacion_id=a.id),0) compensado
  FROM dbo.aplicacion_pago a JOIN dbo.pago p ON p.id=a.pago_id
  JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE a.venta_id=:guiaId
  """,nativeQuery=true)
 List<ParaCorreccion> financierasPorGuia(@Param("guiaId") Integer guiaId);
 // Seek exclusivo a operaciones originales ya referenciadas por aplicaciones.
 // Evita escanear reservas de otras transacciones que esperan la puerta X.
 @Query(value="SELECT CONVERT(varchar(27),registrado_en,126) FROM dbo.operacion WITH (FORCESEEK) WHERE id=:id",nativeQuery=true)
 String instanteOriginal(@Param("id") Integer id);
 // El comando no debe leer metadatos de Operacion: otra reserva puede estar esperando al cliente.
 interface Financiera {
  Integer getId(); Integer getGuiaId(); BigDecimal getMonto(); java.time.LocalDate getFecha();
 }
 @Query("select a.id as id,a.venta.id as guiaId,a.montoAplicado as monto,a.fechaAplicacion as fecha from AplicacionPago a where a.pago.id=:pagoId order by a.operacionId,a.secuencia,a.id")
 List<Financiera> financierasPorPago(@Param("pagoId") Integer pagoId);
 // Primero agregar compensaciones por aplicación; nunca multiplicar originales por sus hijos.
 String NETOS="select a.venta_id as ventaId,case when min(a.monto_aplicado-coalesce(c.monto,0))<0 then cast(-1 as decimal(19,2)) else sum(a.monto_aplicado-coalesce(c.monto,0)) end as monto from dbo.aplicacion_pago a left join (select aplicacion_id,sum(monto) as monto from dbo.compensacion_aplicacion group by aplicacion_id) c on c.aplicacion_id=a.id ";
 @Query(value=NETOS+"join dbo.venta v on v.id=a.venta_id where v.cliente_id=:clienteId group by a.venta_id",nativeQuery=true)
 List<Total> totalesPorCliente(@Param("clienteId") Integer clienteId);
 interface Consulta {
  Integer getId(); Integer getPagoId(); Integer getGuiaId(); String getNumero(); java.math.BigDecimal getMonto();
  java.time.LocalDate getFecha(); Integer getOperacionId();
  Integer getSecuencia(); Integer getActorId(); String getTipoOperacion(); java.time.Instant getRegistradoEn();
 }
 @Query("select a.id as id,a.pago.id as pagoId,a.venta.id as guiaId,a.venta.numeroGuia as numero,a.montoAplicado as monto,a.fechaAplicacion as fecha,a.operacionId as operacionId,a.secuencia as secuencia,o.actorId as actorId,o.tipo as tipoOperacion,o.registradoEn as registradoEn from AplicacionPago a join Operacion o on o.id=a.operacionId where a.pago.id in :ids order by a.pago.id,o.registradoEn,o.id,a.secuencia,a.id")
 java.util.List<Consulta> consultarPorPagos(@Param("ids") java.util.List<Integer> ids);
 boolean existsByVentaId(Integer ventaId);
 interface Total { Integer getVentaId(); BigDecimal getMonto(); }
 @Query(value=NETOS+"where a.venta_id in :ids group by a.venta_id",nativeQuery=true)
 List<Total> totalesPorVentas(@Param("ids") List<Integer> ids);
}
