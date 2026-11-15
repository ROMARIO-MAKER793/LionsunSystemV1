package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.Pago;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface PagoRepository extends JpaRepository<Pago,Integer> {
 interface Consulta {
  Integer getId(); Integer getCobranzaId(); String getCodigo(); java.math.BigDecimal getMonto();
  com.lionsun.cobranzas.entity.MetodoPago getMetodo(); java.time.LocalDate getFecha();
 }
 @Query("select p.id as id,p.cobranza.id as cobranzaId,p.codigoUnico as codigo,p.monto as monto,p.metodo as metodo,p.fechaPago as fecha from Pago p where p.cobranza.id in :ids")
 List<Consulta> consultarPorCobranzas(@Param("ids") List<Integer> ids);
}