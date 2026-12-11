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
    interface Deudor {
        Integer getInvalido(); Integer getClienteId(); String getNombre(); Boolean getActivo();
        java.math.BigDecimal getDeuda(); Long getPendientes();
    }
    @Query(value="""
        WITH ajustes AS (
          SELECT venta_id, SUM(CASE WHEN tipo IN ('INICIAL','APERTURA_HISTORICA') THEN 1 ELSE 0 END) iniciales,
            MAX(CASE WHEN tipo IN ('INICIAL','APERTURA_HISTORICA') THEN tipo END) tipoBase,
            CAST(SUM(CASE WHEN tipo IN ('CORRECCION_ABONO','ANULACION') THEN -monto ELSE monto END) AS decimal(37,2)) vigente,
            SUM(CASE WHEN tipo='ANULACION' THEN 1 ELSE 0 END) anulaciones,
            MAX(CASE WHEN tipo='ANULACION' THEN operacion_id ELSE NULL END) operacionAnulacion
          FROM dbo.ajuste GROUP BY venta_id
        ), compensaciones AS (
          SELECT aplicacion_id,CAST(SUM(monto) AS decimal(37,2)) monto
          FROM dbo.compensacion_aplicacion GROUP BY aplicacion_id
        ), aplicaciones AS (
          SELECT a.venta_id,
            CAST(SUM(CAST(a.monto_aplicado AS decimal(37,2))-COALESCE(c.monto,0)) AS decimal(37,2)) neto,
            MAX(CASE WHEN c.monto>a.monto_aplicado THEN 1 ELSE 0 END) invalido
          FROM dbo.aplicacion_pago a LEFT JOIN compensaciones c ON c.aplicacion_id=a.id
          GROUP BY a.venta_id
        ), saldos AS (
          SELECT v.cliente_id,j.vigente-COALESCE(a.neto,0) pendiente,
            CASE WHEN j.iniciales IS NULL OR j.iniciales<>1
              OR j.tipoBase<>CASE WHEN v.origen='HISTORICA' THEN 'APERTURA_HISTORICA' ELSE 'INICIAL' END
              OR (v.operacion_anulacion_id IS NULL AND (j.vigente<=0 OR j.anulaciones<>0))
              OR (v.operacion_anulacion_id IS NOT NULL AND (j.vigente<>0 OR COALESCE(a.neto,0)<>0
                OR j.anulaciones<>1 OR j.operacionAnulacion<>v.operacion_anulacion_id OR o.tipo IS NULL OR o.tipo<>'ANULAR_GUIA'))
              OR a.invalido=1 OR a.neto<0 OR j.vigente-COALESCE(a.neto,0)<0 THEN 1 ELSE 0 END invalido
          FROM dbo.venta v LEFT JOIN ajustes j ON j.venta_id=v.id
          LEFT JOIN aplicaciones a ON a.venta_id=v.id
          LEFT JOIN dbo.operacion o ON o.id=v.operacion_anulacion_id
        ), integridad AS (
          SELECT COALESCE(MAX(invalido),0) invalido FROM saldos
        ), deudas AS (
          SELECT cliente_id,SUM(CAST(pendiente AS decimal(37,2))) deuda,
            SUM(CAST(CASE WHEN pendiente>0 THEN 1 ELSE 0 END AS bigint)) pendientes
          FROM saldos GROUP BY cliente_id
        ), pagina AS (
          SELECT c.id clienteId,c.nombre,c.activo,d.deuda,d.pendientes
          FROM deudas d JOIN dbo.cliente c ON c.id=d.cliente_id WHERE d.deuda>0
          ORDER BY d.deuda DESC,c.id ASC OFFSET :offset ROWS FETCH NEXT :limite ROWS ONLY
        )
        SELECT i.invalido,p.clienteId,p.nombre,p.activo,p.deuda,p.pendientes
        FROM integridad i LEFT JOIN pagina p ON 1=1 ORDER BY p.deuda DESC,p.clienteId ASC
        """,nativeQuery=true)
    List<Deudor> deudores(@org.springframework.data.repository.query.Param("offset") long offset,
                          @org.springframework.data.repository.query.Param("limite") int limite);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> lockById(Integer id);

    // Puerta de cuenta: S para lecturas/correcciones, X para cobros. UPDLOCK no
    // basta para cobros: permite lectores S durante conversiones sobre varias guias.
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> bloquearCuentaLectura(Integer id);

    @Query(value="SELECT * FROM dbo.cliente WITH (XLOCK,HOLDLOCK,ROWLOCK) WHERE id=:id",nativeQuery=true)
    Optional<Cliente> bloquearCuentaCobro(Integer id);

    // LOCATE busca texto literal: %, _ y [ no se interpretan como comodines LIKE.
    @Query("select c from Cliente c "
            + "where (:nombre is null or locate(lower(:nombre), lower(c.nombre)) > 0) "
            + "and (:dni is null or c.documento = :dni)")
    List<Cliente> buscar(String nombre, String dni, Pageable pageable);
}
