package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.AplicacionPago;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AplicacionPagoRepository extends JpaRepository<AplicacionPago,Integer> {
 boolean existsByVentaId(Integer ventaId);
 interface Total { Integer getVentaId(); BigDecimal getMonto(); }
 @Query("select a.venta.id as ventaId, sum(a.montoAplicado) as monto from AplicacionPago a where a.venta.id in :ids group by a.venta.id")
 List<Total> totalesPorVentas(@Param("ids") List<Integer> ids);
}