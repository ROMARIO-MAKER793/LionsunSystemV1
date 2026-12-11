package com.lionsun.operaciones.repository;

import com.lionsun.operaciones.entity.Operacion;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperacionRepository extends JpaRepository<Operacion, Integer> {
    @org.springframework.data.jpa.repository.Query(value="""
            SELECT COUNT(*) FROM dbo.lote_apertura_historica WITH (HOLDLOCK)
            WHERE id=1 AND estado='EN_CARGA'
            """,nativeQuery=true)
    int lotesEnCarga();
    Optional<Operacion> findByActorIdAndTipoAndClave(Integer actorId, String tipo, String clave);
}
