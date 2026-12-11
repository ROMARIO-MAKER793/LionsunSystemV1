package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Ajuste;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AjusteRepository extends JpaRepository<Ajuste,Integer> {
 interface Cierre {
  Integer getGuiaId(); Integer getOperacionId(); Integer getReferenciaId(); String getTipoOperacion(); java.time.LocalDate getFecha();
 }
 @org.springframework.data.jpa.repository.Query(value="""
 SELECT a.venta_id guiaId,a.operacion_id operacionId,v.operacion_anulacion_id referenciaId,
 o.tipo tipoOperacion,a.fecha_efectiva fecha
 FROM dbo.ajuste a JOIN dbo.venta v ON v.id=a.venta_id
 JOIN dbo.operacion o WITH (FORCESEEK) ON o.id=a.operacion_id
 WHERE a.tipo='ANULACION' AND a.venta_id IN :ids
 """,nativeQuery=true)
 java.util.List<Cierre> cierresPorGuias(@org.springframework.data.repository.query.Param("ids") java.util.List<Integer> ids);
 interface ResumenCuenta { Integer getVentaId(); Long getIniciales(); java.math.BigDecimal getVigente(); }
 @org.springframework.data.jpa.repository.Query("select a.venta.id as ventaId, sum(case when (a.tipo=com.lionsun.guias.entity.TipoAjuste.INICIAL and a.venta.origen=com.lionsun.guias.entity.OrigenVenta.NUEVA) or (a.tipo=com.lionsun.guias.entity.TipoAjuste.APERTURA_HISTORICA and a.venta.origen=com.lionsun.guias.entity.OrigenVenta.HISTORICA) then 1 else 0 end) as iniciales, sum(case when a.tipo in (com.lionsun.guias.entity.TipoAjuste.CORRECCION_ABONO,com.lionsun.guias.entity.TipoAjuste.ANULACION) then -a.monto else a.monto end) as vigente from Ajuste a where a.venta.cliente.id=:clienteId group by a.venta.id")
 java.util.List<ResumenCuenta> resumenCuenta(@org.springframework.data.repository.query.Param("clienteId") Integer clienteId);
 interface Movimiento {
  Integer getVentaId();
  com.lionsun.guias.entity.TipoAjuste getTipo();
  java.math.BigDecimal getMonto();
 }
 @org.springframework.data.jpa.repository.Query("select a.venta.id as ventaId, a.tipo as tipo, a.monto as monto from Ajuste a where a.venta.id in :ids")
 java.util.List<Movimiento> movimientosPorVentas(@org.springframework.data.repository.query.Param("ids") java.util.List<Integer> ids);
 interface ImporteInicial {
  Integer getVentaId();
  java.math.BigDecimal getMonto();
 }
 @org.springframework.data.jpa.repository.Query("select a.venta.id as ventaId, a.monto as monto from Ajuste a where a.venta.id in :ids and a.tipo=:tipo")
 java.util.List<ImporteInicial> importesPorVentasYTipo(
  @org.springframework.data.repository.query.Param("ids") java.util.List<Integer> ids,
  @org.springframework.data.repository.query.Param("tipo") com.lionsun.guias.entity.TipoAjuste tipo);
 @org.springframework.data.jpa.repository.Query("select a.monto from Ajuste a where a.venta.id=:ventaId and a.tipo=:tipo")
 java.util.List<java.math.BigDecimal> importesPorVentaYTipo(
   @org.springframework.data.repository.query.Param("ventaId") Integer ventaId,
   @org.springframework.data.repository.query.Param("tipo") com.lionsun.guias.entity.TipoAjuste tipo);
}
