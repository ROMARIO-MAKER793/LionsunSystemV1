package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Venta;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface VentaRepository extends JpaRepository<Venta,Integer> {
 interface LoteApertura {
  Integer getId();
  java.time.LocalDate getFechaCorte();
  String getEstado();
  String getFuente();
 }
 @org.springframework.data.jpa.repository.Query(value="""
  SELECT id,fecha_corte AS fechaCorte,estado,fuente
  FROM dbo.lote_apertura_historica WHERE id=1
  """,nativeQuery=true)
 Optional<LoteApertura> loteApertura();
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 @org.springframework.data.jpa.repository.Query("select v from Venta v where v.cliente.id=:clienteId")
 java.util.List<Venta> bloquearParaEstadoCuenta(@org.springframework.data.repository.query.Param("clienteId") Integer clienteId);
 @Override
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 Optional<Venta> findById(Integer id);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 Optional<Venta> findByNumeroGuia(String numeroGuia);
 @org.springframework.data.jpa.repository.Query("select v.id from Venta v where v.cliente.id=:clienteId order by v.id")
 java.util.List<Integer> idsPorCliente(@org.springframework.data.repository.query.Param("clienteId") Integer clienteId);
 // Descubrimiento escalar sin lock retenido de guia bajo READ_COMMITTED.
 @org.springframework.data.jpa.repository.Query("select v.cliente.id from Venta v where v.id=:id")
 Optional<Integer> clientePorId(@org.springframework.data.repository.query.Param("id") Integer id);
 @org.springframework.data.jpa.repository.Query("select v.cliente.id from Venta v where v.numeroGuia=:numero")
 Optional<Integer> clientePorNumero(@org.springframework.data.repository.query.Param("numero") String numero);
 boolean existsByNumeroGuia(String numeroGuia);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select v from Venta v where v.id=:id")
 Optional<Venta> lockById(@org.springframework.data.repository.query.Param("id") Integer id);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"cliente","vendedor"})
 org.springframework.data.domain.Slice<Venta> findByClienteId(Integer clienteId,org.springframework.data.domain.Pageable pageable);
}
