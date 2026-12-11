package com.lionsun.operaciones.repository;

import com.lionsun.operaciones.dto.ReporteVentasResponse.Agrupacion;
import com.lionsun.operaciones.dto.ReporteVentasResponse.Perspectiva;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Lectura escalar JDBC sobre el mismo DataSource y transacción administrada por JPA. */
@Repository
public class ReporteVentasRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public ReporteVentasRepository(DataSource dataSource) {
        jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    public record Importes(BigDecimal inicial, BigDecimal cargos, BigDecimal abonos, BigDecimal anulaciones) {}
    public record Metricas(Importes entrega, Importes movimientos, long cantidadEntrega, long cantidadMovimientos) {}
    public record Totales(int invalido, Metricas metricas) {}
    public record GuiaFila(Integer id, String numero, Integer clienteId, String clienteNombre,
            Integer vendedorId, String vendedorNombre, LocalDate entrega, Integer docenas,
            boolean anulada, LocalDate fechaAnulacion, Importes acumulados, Importes movimientos,
            LocalDate ultimaFecha) {}
    public record GrupoFila(Integer id, String nombre, Metricas metricas) {}

    // Cada fila de base representa una guía. No intervienen pagos ni aplicaciones.
    // Los CAST previos a operaciones conservan centavos al sumar decimales SQL Server.
    private static final String BASE = """
        WITH seleccion AS (
          SELECT v.* FROM dbo.venta v
          WHERE v.origen='NUEVA' AND (:cliente IS NULL OR v.cliente_id=:cliente)
            AND (:vendedor IS NULL OR v.vendedor_id=:vendedor)
        ), ajustes AS (
          SELECT a.venta_id,
            SUM(CASE WHEN a.tipo='INICIAL' THEN 1 ELSE 0 END) iniciales,
            SUM(CASE WHEN a.tipo='ANULACION' THEN 1 ELSE 0 END) cierres,
            MAX(CASE WHEN a.tipo='ANULACION' THEN a.operacion_id END) cierre,
            MAX(CASE WHEN a.tipo='ANULACION' THEN a.fecha_efectiva END) fechaAnulacion,
            MAX(CASE WHEN a.monto<=0 OR a.cliente_id<>v.cliente_id OR a.tipo NOT IN
                ('INICIAL','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION') THEN 1 ELSE 0 END) invalido,
            CAST(SUM(CASE WHEN a.tipo='INICIAL' THEN a.monto ELSE 0 END) AS decimal(35,2)) inicial,
            CAST(SUM(CASE WHEN a.tipo='CORRECCION_CARGO' THEN a.monto ELSE 0 END) AS decimal(35,2)) cargos,
            CAST(SUM(CASE WHEN a.tipo='CORRECCION_ABONO' THEN a.monto ELSE 0 END) AS decimal(35,2)) abonos,
            CAST(SUM(CASE WHEN a.tipo='ANULACION' THEN a.monto ELSE 0 END) AS decimal(35,2)) anulacion,
            CAST(SUM(CASE WHEN a.fecha_efectiva BETWEEN :desde AND :hasta AND a.tipo='INICIAL'
                THEN a.monto ELSE 0 END) AS decimal(35,2)) mi,
            CAST(SUM(CASE WHEN a.fecha_efectiva BETWEEN :desde AND :hasta AND a.tipo='CORRECCION_CARGO'
                THEN a.monto ELSE 0 END) AS decimal(35,2)) mc,
            CAST(SUM(CASE WHEN a.fecha_efectiva BETWEEN :desde AND :hasta AND a.tipo='CORRECCION_ABONO'
                THEN a.monto ELSE 0 END) AS decimal(35,2)) ma,
            CAST(SUM(CASE WHEN a.fecha_efectiva BETWEEN :desde AND :hasta AND a.tipo='ANULACION'
                THEN a.monto ELSE 0 END) AS decimal(35,2)) mn,
            MAX(CASE WHEN a.fecha_efectiva BETWEEN :desde AND :hasta THEN a.fecha_efectiva END) ultimaFecha
          FROM dbo.ajuste a JOIN seleccion v ON v.id=a.venta_id GROUP BY a.venta_id
        ), base AS (
          SELECT v.*,a.inicial,a.cargos,a.abonos,a.anulacion,a.fechaAnulacion,
            a.mi,a.mc,a.ma,a.mn,a.ultimaFecha,
            CASE WHEN v.fecha_entrega BETWEEN :desde AND :hasta THEN 1 ELSE 0 END enEntrega,
            CASE WHEN a.iniciales IS NULL OR a.iniciales<>1 OR a.invalido=1
              OR (v.operacion_anulacion_id IS NULL AND
                (a.cierres<>0 OR a.inicial+a.cargos-a.abonos-a.anulacion<=0))
              OR (v.operacion_anulacion_id IS NOT NULL AND
                (a.cierres<>1 OR a.cierre<>v.operacion_anulacion_id
                 OR o.tipo IS NULL OR o.tipo<>'ANULAR_GUIA'
                 OR a.inicial+a.cargos-a.abonos-a.anulacion<>0))
              THEN 1 ELSE 0 END fallo
          FROM seleccion v LEFT JOIN ajustes a ON a.venta_id=v.id
          LEFT JOIN dbo.operacion o ON o.id=v.operacion_anulacion_id
        ), participantes AS (
          SELECT * FROM base WHERE enEntrega=1 OR ultimaFecha IS NOT NULL
        ), contribuciones AS (
          SELECT *,
            CASE WHEN enEntrega=1 THEN inicial ELSE 0 END ei,
            CASE WHEN enEntrega=1 THEN cargos ELSE 0 END ec,
            CASE WHEN enEntrega=1 THEN abonos ELSE 0 END ea,
            CASE WHEN enEntrega=1 THEN anulacion ELSE 0 END en,
            CAST(enEntrega AS bigint) ce,
            CAST(CASE WHEN ultimaFecha IS NULL THEN 0 ELSE 1 END AS bigint) cm
          FROM participantes
        )
        """;
    private static final String SUMAS = """
        COALESCE(SUM(ei),0) ei,COALESCE(SUM(ec),0) ec,COALESCE(SUM(ea),0) ea,COALESCE(SUM(en),0) en,
        COALESCE(SUM(mi),0) mi,COALESCE(SUM(mc),0) mc,COALESCE(SUM(ma),0) ma,COALESCE(SUM(mn),0) mn,
        COALESCE(SUM(ce),0) ce,COALESCE(SUM(cm),0) cm
        """;

    private MapSqlParameterSource parametros(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente) {
        return new MapSqlParameterSource().addValue("desde", desde, Types.DATE).addValue("hasta", hasta, Types.DATE)
                .addValue("vendedor", vendedor, Types.INTEGER).addValue("cliente", cliente, Types.INTEGER);
    }

    public Totales totales(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente) {
        return jdbc.queryForObject(BASE + "SELECT COALESCE(MAX(fallo),0) invalido," + SUMAS + " FROM contribuciones",
                parametros(desde, hasta, vendedor, cliente),
                (r, n) -> new Totales(r.getInt("invalido"), metricas(r)));
    }

    public long contarGuias(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente, Perspectiva perspectiva) {
        return jdbc.queryForObject(BASE + "SELECT COUNT_BIG(*) FROM participantes WHERE " + condicion(perspectiva),
                parametros(desde, hasta, vendedor, cliente), Long.class);
    }

    public List<GuiaFila> guias(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente,
            Perspectiva perspectiva, long salto, int limite) {
        String orden = perspectiva == Perspectiva.ENTREGA ? "b.fecha_entrega" : "b.ultimaFecha";
        return jdbc.query(BASE + """
            SELECT b.*,c.nombre clienteNombre,u.nombre vendedorNombre
            FROM participantes b JOIN dbo.cliente c ON c.id=b.cliente_id
            LEFT JOIN dbo.usuario u ON u.id=b.vendedor_id WHERE
            """ + condicion(perspectiva) + " ORDER BY " + orden + " DESC,b.id DESC OFFSET :salto ROWS FETCH NEXT :limite ROWS ONLY",
                parametros(desde, hasta, vendedor, cliente).addValue("salto", salto).addValue("limite", limite),
                (r, n) -> new GuiaFila(r.getInt("id"), r.getString("numero_guia"), r.getInt("cliente_id"),
                        r.getString("clienteNombre"), r.getObject("vendedor_id", Integer.class), r.getString("vendedorNombre"),
                        fecha(r, "fecha_entrega"), r.getObject("cantidad_docenas", Integer.class),
                        r.getObject("operacion_anulacion_id") != null, fecha(r, "fechaAnulacion"),
                        new Importes(r.getBigDecimal("inicial"), r.getBigDecimal("cargos"),
                                r.getBigDecimal("abonos"), r.getBigDecimal("anulacion")), movimientos(r), fecha(r, "ultimaFecha")));
    }

    public long contarGrupos(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente, Agrupacion agrupacion) {
        String columna = columna(agrupacion);
        return jdbc.queryForObject(BASE + "SELECT COUNT_BIG(*) FROM (SELECT " + columna
                + " FROM participantes GROUP BY " + columna + ") grupos",
                parametros(desde, hasta, vendedor, cliente), Long.class);
    }

    public List<GrupoFila> grupos(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente,
            Agrupacion agrupacion, long salto, int limite) {
        String columna = columna(agrupacion);
        String tabla = agrupacion == Agrupacion.VENDEDOR ? "dbo.usuario" : "dbo.cliente";
        return jdbc.query(BASE + ", grupos AS (SELECT " + columna + " id," + SUMAS
                + " FROM contribuciones GROUP BY " + columna + ") SELECT g.*,m.nombre FROM grupos g LEFT JOIN "
                + tabla + " m ON m.id=g.id ORDER BY CASE WHEN g.id IS NULL THEN 0 ELSE 1 END,g.id"
                + " OFFSET :salto ROWS FETCH NEXT :limite ROWS ONLY",
                parametros(desde, hasta, vendedor, cliente).addValue("salto", salto).addValue("limite", limite),
                (r, n) -> new GrupoFila(r.getObject("id", Integer.class), r.getString("nombre"), metricas(r)));
    }

    private static String condicion(Perspectiva perspectiva) {
        return perspectiva == Perspectiva.ENTREGA ? "enEntrega=1" : "ultimaFecha IS NOT NULL";
    }
    private static String columna(Agrupacion agrupacion) {
        return agrupacion == Agrupacion.VENDEDOR ? "vendedor_id" : "cliente_id";
    }
    private static LocalDate fecha(ResultSet r, String columna) throws SQLException {
        var fecha = r.getDate(columna);
        return fecha == null ? null : fecha.toLocalDate();
    }
    private static Importes movimientos(ResultSet r) throws SQLException {
        return new Importes(r.getBigDecimal("mi"), r.getBigDecimal("mc"), r.getBigDecimal("ma"), r.getBigDecimal("mn"));
    }
    private static Metricas metricas(ResultSet r) throws SQLException {
        return new Metricas(new Importes(r.getBigDecimal("ei"), r.getBigDecimal("ec"),
                r.getBigDecimal("ea"), r.getBigDecimal("en")), movimientos(r), r.getLong("ce"), r.getLong("cm"));
    }
}
