package com.lionsun.guias.repository;
import com.lionsun.guias.entity.Venta;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface VentaRepository extends JpaRepository<Venta,Integer> {
 Optional<Venta> findByNumeroGuia(String numeroGuia);
 boolean existsByNumeroGuia(String numeroGuia);
}
