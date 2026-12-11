package com.lionsun.operaciones.repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.*;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

/** Historial de Ajuste: sin pagos, aplicaciones ni snapshots JSON de auditoría. */
@Repository
public class MovimientosGuiasClienteRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public MovimientosGuiasClienteRepository(DataSource ds) { jdbc=new NamedParameterJdbcTemplate(ds); }
    public record Resumen(int invalido, long cantidad) {}
    public record Fila(Integer ajusteId, String tipo, Integer guiaId, String numeroGuia, BigDecimal monto,
            LocalDate fecha, Integer operacionId, String tipoOperacion, Integer secuencia,
            Integer actorId, String actorNombre, Instant registradoEn, String motivo) {}
    private static final String BASE="""
        WITH guias AS (
          SELECT * FROM dbo.venta WHERE cliente_id=:cliente AND (:guia IS NULL OR id=:guia)
        ), filas AS (
          SELECT a.id ajusteId,a.tipo,g.id guiaId,g.numero_guia,a.monto,a.fecha_efectiva,
            a.operacion_id,o.tipo tipoOperacion,a.secuencia,o.actor_id,u.nombre actorNombre,
            o.registrado_en,o.motivo,
            CASE WHEN a.id IS NULL OR a.id<=0 OR g.id<=0 OR a.monto<=0 OR a.cliente_id<>g.cliente_id OR a.secuencia<=0
              OR a.fecha_efectiva IS NULL OR o.id IS NULL OR u.id IS NULL OR o.registrado_en IS NULL
              OR a.tipo NOT IN ('INICIAL','APERTURA_HISTORICA','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION')
              OR (a.tipo='INICIAL' AND (g.origen<>'NUEVA' OR o.tipo<>'REGISTRAR_GUIA' OR a.operacion_id<>g.operacion_alta_id))
              OR (a.tipo='APERTURA_HISTORICA' AND (g.origen<>'HISTORICA' OR o.tipo<>'REGISTRAR_APERTURA_HISTORICA'
                OR a.operacion_id<>g.operacion_alta_id OR a.fecha_efectiva<>g.fecha_corte))
              OR (a.tipo IN ('CORRECCION_CARGO','CORRECCION_ABONO') AND o.tipo<>'CORREGIR_IMPORTE_GUIA')
              OR (a.tipo='ANULACION' AND o.tipo<>'ANULAR_GUIA')
              OR (a.tipo<>'INICIAL' AND (o.motivo IS NULL OR LEN(LTRIM(RTRIM(o.motivo)))=0))
              THEN 1 ELSE 0 END invalido
          FROM guias g LEFT JOIN dbo.ajuste a ON a.venta_id=g.id
          LEFT JOIN dbo.operacion o ON o.id=a.operacion_id LEFT JOIN dbo.usuario u ON u.id=o.actor_id
        ), cierres AS (
          SELECT g.id,g.operacion_anulacion_id,
            SUM(CASE WHEN f.tipo IN ('INICIAL','APERTURA_HISTORICA') THEN 1 ELSE 0 END) iniciales,
            SUM(CASE WHEN f.tipo='ANULACION' THEN 1 ELSE 0 END) anulaciones,
            MAX(CASE WHEN f.tipo='ANULACION' THEN f.operacion_id END) cierre
          FROM guias g LEFT JOIN filas f ON f.guiaId=g.id GROUP BY g.id,g.operacion_anulacion_id
        )
        """;
    private MapSqlParameterSource parametros(Integer cliente,Integer guia) {
        return new MapSqlParameterSource().addValue("cliente",cliente,Types.INTEGER).addValue("guia",guia,Types.INTEGER);
    }
    public boolean existeCliente(Integer cliente) {
        return jdbc.queryForObject("SELECT COUNT_BIG(*) FROM dbo.cliente WHERE id=:cliente",parametros(cliente,null),Long.class)==1L;
    }
    public Resumen resumen(Integer cliente,Integer guia) {
        return jdbc.queryForObject(BASE+"""
            SELECT CASE WHEN EXISTS(SELECT 1 FROM filas WHERE invalido=1)
              OR EXISTS(SELECT 1 FROM cierres WHERE iniciales<>1
                OR (operacion_anulacion_id IS NULL AND anulaciones<>0)
                OR (operacion_anulacion_id IS NOT NULL AND
                  (anulaciones<>1 OR cierre<>operacion_anulacion_id)))
              THEN 1 ELSE 0 END invalido,
              (SELECT COUNT_BIG(*) FROM filas WHERE ajusteId IS NOT NULL) cantidad
            """,parametros(cliente,guia),(r,n)->new Resumen(r.getInt("invalido"),r.getLong("cantidad")));
    }
    public List<Fila> movimientos(Integer cliente,Integer guia,long salto,int size) {
        return jdbc.query(BASE+"""
            SELECT *,CONVERT(varchar(27),registrado_en,126) registroUtc FROM filas
            ORDER BY registrado_en DESC,operacion_id DESC,secuencia DESC,ajusteId DESC
            OFFSET :salto ROWS FETCH NEXT :size ROWS ONLY
            """,parametros(cliente,guia).addValue("salto",salto).addValue("size",size),
                (r,n)->new Fila(r.getInt("ajusteId"),r.getString("tipo"),r.getInt("guiaId"),r.getString("numero_guia"),
                        r.getBigDecimal("monto"),r.getDate("fecha_efectiva").toLocalDate(),r.getInt("operacion_id"),
                        r.getString("tipoOperacion"),r.getInt("secuencia"),r.getInt("actor_id"),r.getString("actorNombre"),
                        LocalDateTime.parse(r.getString("registroUtc")).toInstant(ZoneOffset.UTC),r.getString("motivo")));
    }
}
