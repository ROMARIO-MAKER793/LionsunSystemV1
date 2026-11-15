package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.Pago;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface PagoRepository extends JpaRepository<Pago,Integer> {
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
