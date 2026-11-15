package com.lionsun.cobranzas.repository;
import com.lionsun.cobranzas.entity.Cobranza;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.util.Optional;
public interface CobranzaRepository extends JpaRepository<Cobranza,Integer> {
 interface Cabecera {
  Integer getId(); Integer getClienteId(); String getClienteNombre(); Integer getResponsableId(); String getResponsableNombre();
  Integer getOperacionId(); java.time.Instant getRegistradoEn();
 }
 String BASE="select c.id as id,c.cliente.id as clienteId,c.cliente.nombre as clienteNombre,c.vendedor.id as responsableId,c.vendedor.nombre as responsableNombre,c.operacionId as operacionId,o.registradoEn as registradoEn from Cobranza c join Operacion o on o.id=c.operacionId ";
 @Query(BASE+"where c.cliente.id=:clienteId order by o.registradoEn desc,c.id desc")
 Slice<Cabecera> historial(@Param("clienteId") Integer clienteId,Pageable pageable);
 @Query(BASE+"where c.id=:id") Optional<Cabecera> cabecera(@Param("id") Integer id);
 @Query("select c.cliente.id from Cobranza c where c.id=:id") Optional<Integer> clientePorId(@Param("id") Integer id);
}