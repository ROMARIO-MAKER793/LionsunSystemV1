package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.Pago;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface PagoRepository extends JpaRepository<Pago,Integer> {
 interface Credito {
  Integer getPagoId(); String getCodigoPago(); Integer getCobranzaId(); Integer getOperacionId();
  java.time.LocalDate getFechaPago(); java.math.BigDecimal getMonto();
  java.math.BigDecimal getAplicadoNeto(); Integer getRevertido(); Integer getInvalido();
 }
 // Agregar compensaciones antes de unir aplicaciones evita multiplicar dinero.
 // Se recuperan todos los pagos del cliente para validar también fuera de página.
 @Query(value="""
  WITH compensaciones AS (
   SELECT aplicacion_id, CAST(SUM(monto) AS decimal(37,2)) monto,
    MAX(CASE WHEN monto<=0 THEN 1 ELSE 0 END) invalido
   FROM dbo.compensacion_aplicacion GROUP BY aplicacion_id
  ), netos AS (
   SELECT a.pago_id,
    CAST(SUM(CAST(a.monto_aplicado AS decimal(37,2))-COALESCE(c.monto,0)) AS decimal(37,2)) aplicado,
    MAX(CASE WHEN a.monto_aplicado<=0 OR c.invalido=1 OR c.monto>a.monto_aplicado
      OR (v.cliente_id<>co.cliente_id AND a.monto_aplicado>COALESCE(c.monto,0))
      THEN 1 ELSE 0 END) invalido
   FROM dbo.aplicacion_pago a
   JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id
   JOIN dbo.venta v ON v.id=a.venta_id
   LEFT JOIN compensaciones c ON c.aplicacion_id=a.id
   WHERE co.cliente_id=:clienteId GROUP BY a.pago_id
  )
  SELECT p.id pagoId,p.codigo_unico codigoPago,p.cobranza_id cobranzaId,
   co.operacion_id operacionId,p.fecha_pago fechaPago,p.monto,
   COALESCE(n.aplicado,0) aplicadoNeto,COALESCE(n.invalido,0) invalido,
   CASE WHEN r.id IS NULL THEN 0 ELSE 1 END revertido
  FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id
  LEFT JOIN netos n ON n.pago_id=p.id LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id
  WHERE co.cliente_id=:clienteId ORDER BY p.fecha_pago,p.id
  """,nativeQuery=true)
 List<Credito> creditoPorCliente(@Param("clienteId") Integer clienteId);

 interface MovimientoCredito {
  String getTipo(); Integer getReferenciaId(); Integer getPagoId(); String getCodigoPago();
  Integer getCobranzaId(); Integer getGuiaId(); Integer getAplicacionId(); Integer getOperacionId();
  String getTipoOperacion(); Integer getActorId(); java.time.LocalDate getFechaEfectiva();
  String getRegistradoEnUtc(); java.math.BigDecimal getImporte();
 }
 @Query(value="""
  WITH eventos AS (
   SELECT 'INGRESO_PAGO' tipo, p.id referenciaId,p.id pagoId,p.cobranza_id cobranzaId,
    CAST(NULL AS int) guiaId,CAST(NULL AS int) aplicacionId,co.operacion_id operacionId,
    p.fecha_pago fechaEfectiva,p.monto importe
   FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id=:clienteId
   UNION ALL
   SELECT 'APLICACION_PAGO',a.id,p.id,p.cobranza_id,a.venta_id,a.id,a.operacion_id,a.fecha_aplicacion,a.monto_aplicado
   FROM dbo.aplicacion_pago a JOIN dbo.pago p ON p.id=a.pago_id
   JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id=:clienteId
   UNION ALL
   SELECT 'COMPENSACION_APLICACION',c.id,p.id,p.cobranza_id,a.venta_id,a.id,c.operacion_id,c.fecha_efectiva,c.monto
   FROM dbo.compensacion_aplicacion c JOIN dbo.aplicacion_pago a ON a.id=c.aplicacion_id
   JOIN dbo.pago p ON p.id=a.pago_id JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id=:clienteId
   UNION ALL
   SELECT 'REVERSION_PAGO',r.id,p.id,p.cobranza_id,NULL,NULL,r.operacion_id,r.fecha_efectiva,p.monto
   FROM dbo.reversion_pago r JOIN dbo.pago p ON p.id=r.pago_id
   JOIN dbo.cobranza co ON co.id=p.cobranza_id WHERE co.cliente_id=:clienteId
  )
  SELECT e.*,p.codigo_unico codigoPago,o.tipo tipoOperacion,o.actor_id actorId,
   CONVERT(varchar(27),o.registrado_en,126) registradoEnUtc
  FROM eventos e JOIN dbo.pago p ON p.id=e.pagoId JOIN dbo.operacion o ON o.id=e.operacionId
  ORDER BY o.registrado_en DESC,o.id DESC,e.tipo ASC,e.referenciaId DESC
  OFFSET :offset ROWS FETCH NEXT :limite ROWS ONLY
  """,nativeQuery=true)
 List<MovimientoCredito> movimientosCredito(@Param("clienteId") Integer clienteId,
         @Param("offset") long offset,@Param("limite") int limite);
 @Query("select p.cobranza.cliente.id from Pago p where p.id=:id")
 java.util.Optional<Integer> clientePorId(Integer id);
 interface Ultimo {
  Integer getPagoId(); String getCodigoPago(); Integer getCobranzaId(); java.math.BigDecimal getMonto();
  com.lionsun.cobranzas.entity.MetodoPago getMetodoPago(); java.time.LocalDate getFechaPago();
  Integer getOperacionId(); java.time.Instant getRegistradoEn();
 }
 @Query("select p.id as pagoId,p.codigoUnico as codigoPago,p.cobranza.id as cobranzaId,p.monto as monto,p.metodo as metodoPago,p.fechaPago as fechaPago,p.cobranza.operacionId as operacionId,o.registradoEn as registradoEn from Pago p join Operacion o on o.id=p.cobranza.operacionId where p.cobranza.cliente.id=:clienteId and not exists (select r.id from ReversionPago r where r.pagoId=p.id) order by p.fechaPago desc,p.id desc")
 List<Ultimo> ultimoPorCliente(@Param("clienteId") Integer clienteId,org.springframework.data.domain.Pageable pageable);
 interface Consulta {
  Integer getId(); Integer getCobranzaId(); String getCodigo(); java.math.BigDecimal getMonto();
  com.lionsun.cobranzas.entity.MetodoPago getMetodo(); java.time.LocalDate getFecha();
 }
 @Query("select p.id as id,p.cobranza.id as cobranzaId,p.codigoUnico as codigo,p.monto as monto,p.metodo as metodo,p.fechaPago as fecha from Pago p where p.cobranza.id in :ids")
 List<Consulta> consultarPorCobranzas(@Param("ids") List<Integer> ids);
}
