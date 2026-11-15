package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.CompensacionAplicacion;
import org.springframework.data.jpa.repository.*;
public interface CompensacionAplicacionRepository extends JpaRepository<CompensacionAplicacion,Integer> {
 @Query("select count(c) from CompensacionAplicacion c where c.aplicacionId in (select a.id from AplicacionPago a where a.pago.id=:pagoId)")
 long contarPorPago(Integer pagoId);
}
