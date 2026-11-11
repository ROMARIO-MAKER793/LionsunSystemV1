package com.lionsun.clientes.repository;

import com.lionsun.clientes.entity.Cliente;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ClienteRepository extends JpaRepository<Cliente, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> lockById(Integer id);

    // LOCATE busca texto literal: %, _ y [ no se interpretan como comodines LIKE.
    @Query("select c from Cliente c "
            + "where (:nombre is null or locate(lower(:nombre), lower(c.nombre)) > 0) "
            + "and (:dni is null or c.documento = :dni)")
    List<Cliente> buscar(String nombre, String dni, Pageable pageable);
}
