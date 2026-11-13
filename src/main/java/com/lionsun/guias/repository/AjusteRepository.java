package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Ajuste;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AjusteRepository extends JpaRepository<Ajuste,Integer> {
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
