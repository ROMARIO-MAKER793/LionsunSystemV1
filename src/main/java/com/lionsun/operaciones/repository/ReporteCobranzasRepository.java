package com.lionsun.operaciones.repository;

import com.lionsun.cobranzas.entity.MetodoPago;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.*;
import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

/** Proyecciones de dinero original. No une aplicaciones ni compensaciones. */
@Repository
public class ReporteCobranzasRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public ReporteCobranzasRepository(DataSource ds) { jdbc = new NamedParameterJdbcTemplate(ds); }
    public record Resumen(int invalido, BigDecimal bruto, BigDecimal reversiones, long ingresos, long reversos) {}
    public record Fila(Tipo tipo, Integer referenciaId, Integer pagoId, String codigoPago, Integer cobranzaId,
            LocalDate fecha, LocalDate fechaPago, MetodoPago metodo, Persona cliente, Persona cobrador,
            Persona actor, Integer operacionId, Instant registradoEn, BigDecimal monto, boolean revertido, String referencia) {}
    public record GrupoFila(String metodo, Integer cobradorId, String nombre, Resumen resumen) {}
    private static final String BASE = """
        WITH pagos AS (
          SELECT p.*,co.cliente_id,co.vendedor_id,co.operacion_id ingresoOperacion,
            oi.actor_id ingresoActor,oi.tipo ingresoTipo,
            CONVERT(varchar(27),oi.registrado_en,126) ingresoRegistro,
            r.id reversionId,r.operacion_id reversoOperacion,r.fecha_efectiva reversoFecha,
            orv.actor_id reversoActor,orv.tipo reversoTipo,
            CONVERT(varchar(27),orv.registrado_en,126) reversoRegistro,
            cl.nombre clienteNombre,u.nombre cobradorNombre,ui.nombre ingresoNombre,ur.nombre reversoNombre,
            CASE WHEN p.monto<=0 OR p.metodo NOT IN ('EFECTIVO','YAPE','PLIN','TRANSFERENCIA_BCP')
              OR co.id IS NULL OR cl.id IS NULL OR u.id IS NULL OR ui.id IS NULL
              OR oi.tipo IS NULL OR oi.tipo<>'REGISTRAR_COBRANZA'
              OR (r.id IS NOT NULL AND (orv.tipo IS NULL OR orv.tipo<>'REVERTIR_PAGO'
                OR ur.id IS NULL OR r.fecha_efectiva<p.fecha_pago))
              THEN 1 ELSE 0 END invalido
          FROM dbo.pago p LEFT JOIN dbo.cobranza co ON co.id=p.cobranza_id
          LEFT JOIN dbo.cliente cl ON cl.id=co.cliente_id LEFT JOIN dbo.usuario u ON u.id=co.vendedor_id
          LEFT JOIN dbo.operacion oi ON oi.id=co.operacion_id LEFT JOIN dbo.usuario ui ON ui.id=oi.actor_id
          LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id
          LEFT JOIN dbo.operacion orv ON orv.id=r.operacion_id LEFT JOIN dbo.usuario ur ON ur.id=orv.actor_id
          WHERE (:cliente IS NULL OR co.cliente_id=:cliente)
            AND (:cobrador IS NULL OR co.vendedor_id=:cobrador)
            AND (:metodo IS NULL OR p.metodo=:metodo)
        ), eventos AS (
          SELECT *, 'INGRESO_PAGO' tipo,id referenciaId,fecha_pago fecha,
            ingresoOperacion operacion,ingresoActor actor,ingresoNombre actorNombre,ingresoRegistro registro
          FROM pagos WHERE fecha_pago BETWEEN :desde AND :hasta
          UNION ALL
          SELECT *, 'REVERSION_PAGO',reversionId,reversoFecha,
            reversoOperacion,reversoActor,reversoNombre,reversoRegistro
          FROM pagos WHERE reversoFecha BETWEEN :desde AND :hasta
        )
        """;
    private static final String SUMAS = """
        COALESCE(MAX(invalido),0) invalido,
        COALESCE(SUM(CASE WHEN tipo='INGRESO_PAGO' THEN monto ELSE 0 END),0) bruto,
        COALESCE(SUM(CASE WHEN tipo='REVERSION_PAGO' THEN monto ELSE 0 END),0) reversiones,
        COALESCE(SUM(CAST(CASE WHEN tipo='INGRESO_PAGO' THEN 1 ELSE 0 END AS bigint)),0) ingresos,
        COALESCE(SUM(CAST(CASE WHEN tipo='REVERSION_PAGO' THEN 1 ELSE 0 END AS bigint)),0) reversos
        """;
    private MapSqlParameterSource parametros(LocalDate desde, LocalDate hasta, Integer cliente, MetodoPago metodo, Integer cobrador) {
        return new MapSqlParameterSource().addValue("desde",desde,Types.DATE).addValue("hasta",hasta,Types.DATE)
                .addValue("cliente",cliente,Types.INTEGER).addValue("cobrador",cobrador,Types.INTEGER)
                .addValue("metodo",metodo==null?null:metodo.name(),Types.VARCHAR);
    }
    public Resumen totales(LocalDate desde, LocalDate hasta, Integer cliente, MetodoPago metodo, Integer cobrador) {
        return jdbc.queryForObject(BASE+"SELECT "+SUMAS+" FROM eventos",parametros(desde,hasta,cliente,metodo,cobrador),(r,n)->resumen(r));
    }
    public List<Fila> eventos(LocalDate desde, LocalDate hasta, Integer cliente, MetodoPago metodo, Integer cobrador, long salto, int size) {
        return jdbc.query(BASE+"SELECT * FROM eventos ORDER BY fecha DESC,registro DESC,operacion DESC,tipo ASC,referenciaId DESC OFFSET :salto ROWS FETCH NEXT :size ROWS ONLY",
                parametros(desde,hasta,cliente,metodo,cobrador).addValue("salto",salto).addValue("size",size),
                (r,n)->new Fila(Tipo.valueOf(r.getString("tipo")),r.getInt("referenciaId"),r.getInt("id"),r.getString("codigo_unico"),
                        r.getInt("cobranza_id"),r.getDate("fecha").toLocalDate(),r.getDate("fecha_pago").toLocalDate(),
                        MetodoPago.valueOf(r.getString("metodo")),new Persona(r.getInt("cliente_id"),r.getString("clienteNombre")),
                        new Persona(r.getInt("vendedor_id"),r.getString("cobradorNombre")),new Persona(r.getInt("actor"),r.getString("actorNombre")),
                        r.getInt("operacion"),LocalDateTime.parse(r.getString("registro")).toInstant(ZoneOffset.UTC),
                        r.getBigDecimal("monto"),r.getObject("reversionId")!=null,r.getString("referencia_externa")));
    }
    public long contarGrupos(LocalDate desde, LocalDate hasta, Integer cliente, MetodoPago metodo, Integer cobrador, Agrupacion agrupacion) {
        return jdbc.queryForObject(BASE+"SELECT COUNT_BIG(*) FROM (SELECT "+columna(agrupacion)+" FROM eventos GROUP BY "+columna(agrupacion)+") g",
                parametros(desde,hasta,cliente,metodo,cobrador),Long.class);
    }
    public List<GrupoFila> grupos(LocalDate desde, LocalDate hasta, Integer cliente, MetodoPago metodo, Integer cobrador, Agrupacion agrupacion, long salto, int size) {
        boolean porMetodo=agrupacion==Agrupacion.METODO;
        return jdbc.query(BASE+"SELECT "+(porMetodo?"metodo,CAST(NULL AS int) cobradorId,CAST(NULL AS nvarchar(100)) nombre,":"CAST(NULL AS varchar(24)) metodo,vendedor_id cobradorId,MAX(cobradorNombre) nombre,")
                +SUMAS+" FROM eventos GROUP BY "+columna(agrupacion)+" ORDER BY "+columna(agrupacion)
                +" OFFSET :salto ROWS FETCH NEXT :size ROWS ONLY",
                parametros(desde,hasta,cliente,metodo,cobrador).addValue("salto",salto).addValue("size",size),
                (r,n)->new GrupoFila(r.getString("metodo"),r.getObject("cobradorId",Integer.class),r.getString("nombre"),resumen(r)));
    }
    private static String columna(Agrupacion a) { return a==Agrupacion.METODO?"metodo":"vendedor_id"; }
    private static Resumen resumen(ResultSet r) throws SQLException {
        return new Resumen(r.getInt("invalido"),r.getBigDecimal("bruto"),r.getBigDecimal("reversiones"),r.getLong("ingresos"),r.getLong("reversos"));
    }
}
