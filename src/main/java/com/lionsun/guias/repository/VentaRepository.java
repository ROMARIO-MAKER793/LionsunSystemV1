package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Venta;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface VentaRepository extends JpaRepository<Venta,Integer> {
 @Override
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 Optional<Venta> findById(Integer id);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 Optional<Venta> findByNumeroGuia(String numeroGuia);
 boolean existsByNumeroGuia(String numeroGuia);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select v from Venta v where v.id=:id")
 Optional<Venta> lockById(@org.springframework.data.repository.query.Param("id") Integer id);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
 @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"cliente","vendedor"})
 org.springframework.data.domain.Slice<Venta> findByClienteId(Integer clienteId,org.springframework.data.domain.Pageable pageable);
}
