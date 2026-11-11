package com.lionsun.f2;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperacionRepository extends JpaRepository<Operacion, Integer> {
    Optional<Operacion> findByActorIdAndTipoAndClave(Integer actorId, String tipo, String clave);
}