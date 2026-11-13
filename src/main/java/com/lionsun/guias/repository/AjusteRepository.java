package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Ajuste;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AjusteRepository extends JpaRepository<Ajuste,Integer> {
 @org.springframework.data.jpa.repository.Query("select a.monto from Ajuste a where a.venta.id=:ventaId and a.tipo=:tipo")
 java.util.List<java.math.BigDecimal> importesPorVentaYTipo(
   @org.springframework.data.repository.query.Param("ventaId") Integer ventaId,
   @org.springframework.data.repository.query.Param("tipo") com.lionsun.guias.entity.TipoAjuste tipo);
}
