package com.lionsun.operaciones.repository;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

/** Proyecciones actuales: mismas preagregaciones e invariantes de F6-A, sin corte histórico. */
@Repository
public class ReporteDeudoresRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public ReporteDeudoresRepository(DataSource ds) { jdbc=new NamedParameterJdbcTemplate(ds); }
    public record Resultado(int invalido, Totales totales) {}
    private static final String BASE = """
WITH ajustes AS (
          SELECT a.venta_id,
            SUM(CASE WHEN a.tipo IN ('INICIAL','APERTURA_HISTORICA') THEN 1 ELSE 0 END) iniciales,
            CAST(SUM(CASE WHEN a.tipo IN ('INICIAL','APERTURA_HISTORICA') THEN a.monto ELSE 0 END) AS decimal(35,2)) inicial,
            CAST(SUM(CASE WHEN a.tipo='CORRECCION_CARGO' THEN a.monto ELSE 0 END) AS decimal(35,2)) cargos,
            CAST(SUM(CASE WHEN a.tipo='CORRECCION_ABONO' THEN a.monto ELSE 0 END) AS decimal(35,2)) abonos,
            CAST(SUM(CASE WHEN a.tipo='ANULACION' THEN a.monto ELSE 0 END) AS decimal(35,2)) anulacion,
            SUM(CASE WHEN a.tipo='ANULACION' THEN 1 ELSE 0 END) cierres,
            MAX(CASE WHEN a.tipo='ANULACION' THEN a.operacion_id END) cierre,
            MAX(CASE WHEN a.monto<=0 OR a.cliente_id<>v.cliente_id OR a.tipo NOT IN
              ('INICIAL','APERTURA_HISTORICA','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION')
              OR (a.tipo='INICIAL' AND v.origen<>'NUEVA')
              OR (a.tipo='APERTURA_HISTORICA' AND (v.origen<>'HISTORICA' OR a.fecha_efectiva<>v.fecha_corte
                OR a.operacion_id<>v.operacion_alta_id)) THEN 1 ELSE 0 END) invalido
          FROM dbo.ajuste a JOIN dbo.venta v ON v.id=a.venta_id GROUP BY a.venta_id
        ), compensaciones AS (
          SELECT aplicacion_id, CAST(SUM(monto) AS decimal(35,2)) monto,
            MAX(CASE WHEN monto<=0 THEN 1 ELSE 0 END) invalido
          FROM dbo.compensacion_aplicacion GROUP BY aplicacion_id
        ), netos AS (
          SELECT v.cliente_id guiaCliente,co.cliente_id pagoCliente,a.venta_id,a.pago_id, CAST(a.monto_aplicado-COALESCE(c.monto,0) AS decimal(35,2)) neto,
            CASE WHEN a.monto_aplicado<=0 OR c.invalido=1 OR c.monto>a.monto_aplicado
              OR (v.cliente_id<>co.cliente_id AND a.monto_aplicado>COALESCE(c.monto,0))
              THEN 1 ELSE 0 END invalido
          FROM dbo.aplicacion_pago a LEFT JOIN compensaciones c ON c.aplicacion_id=a.id
          JOIN dbo.venta v ON v.id=a.venta_id JOIN dbo.pago p ON p.id=a.pago_id
          JOIN dbo.cobranza co ON co.id=p.cobranza_id
        ), porGuia AS (
          SELECT venta_id,CAST(SUM(neto) AS decimal(35,2)) aplicado FROM netos GROUP BY venta_id
        ), porPago AS (
          SELECT pago_id,CAST(SUM(neto) AS decimal(35,2)) aplicado FROM netos GROUP BY pago_id
        ), guias AS (
          SELECT v.id,v.cliente_id,v.fecha_entrega,v.operacion_anulacion_id,
            j.inicial,j.cargos,j.abonos,j.anulacion,
            CAST(j.inicial+j.cargos-j.abonos-j.anulacion AS decimal(35,2)) obligacion,
            COALESCE(a.aplicado,CAST(0 AS decimal(35,2))) aplicado,
            CASE WHEN j.iniciales IS NULL OR j.iniciales<>1 OR j.invalido=1
              OR (v.operacion_anulacion_id IS NULL AND j.cierres<>0)
              OR (v.operacion_anulacion_id IS NOT NULL AND
                (j.cierres<>1 OR j.cierre<>v.operacion_anulacion_id OR o.tipo IS NULL OR o.tipo<>'ANULAR_GUIA'))
              THEN 1 ELSE 0 END invalido
          FROM dbo.venta v LEFT JOIN ajustes j ON j.venta_id=v.id
          LEFT JOIN porGuia a ON a.venta_id=v.id LEFT JOIN dbo.operacion o ON o.id=v.operacion_anulacion_id
        ), saldos AS (
          SELECT *,CAST(obligacion-aplicado AS decimal(35,2)) saldo,
            CASE WHEN invalido=1 OR aplicado<0 OR obligacion<0 OR obligacion<aplicado
              OR (operacion_anulacion_id IS NULL AND obligacion<=0)
              OR (operacion_anulacion_id IS NOT NULL AND (obligacion<>0 OR aplicado<>0))
              THEN 1 ELSE 0 END fallo FROM guias
        ), clientes AS (
          SELECT cliente_id,CAST(SUM(saldo) AS decimal(35,2)) deuda FROM saldos GROUP BY cliente_id
        ), fuentes AS (
          SELECT co.cliente_id,p.id,p.monto,COALESCE(a.aplicado,CAST(0 AS decimal(35,2))) aplicado,
            CAST(CASE WHEN r.id IS NULL THEN p.monto ELSE 0 END AS decimal(35,2)) vigente,
            CASE WHEN p.monto<=0 OR a.aplicado<0 OR a.aplicado>p.monto
              OR (r.id IS NOT NULL AND (COALESCE(a.aplicado,0)<>0 OR o.tipo IS NULL OR o.tipo<>'REVERTIR_PAGO'))
              THEN 1 ELSE 0 END invalido
          FROM dbo.pago p JOIN dbo.cobranza co ON co.id=p.cobranza_id LEFT JOIN porPago a ON a.pago_id=p.id
          LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id LEFT JOIN dbo.operacion o ON o.id=r.operacion_id
                ), alcance AS (
          SELECT * FROM dbo.cliente WHERE :cliente IS NULL OR id=:cliente
        ), pendientes AS (
          SELECT *,DATEDIFF(day,fecha_entrega,:fecha) dias FROM saldos WHERE saldo>0
        ), agrupados AS (
          SELECT cliente_id,SUM(saldo) deuda,COUNT_BIG(*) cantidad,MIN(fecha_entrega) antigua,MAX(dias) dias,
            SUM(CASE WHEN dias BETWEEN 0 AND 30 THEN saldo ELSE 0 END) t0,
            SUM(CASE WHEN dias BETWEEN 31 AND 60 THEN saldo ELSE 0 END) t1,
            SUM(CASE WHEN dias BETWEEN 61 AND 90 THEN saldo ELSE 0 END) t2,
            SUM(CASE WHEN dias>90 THEN saldo ELSE 0 END) t3,
            SUM(CAST(CASE WHEN dias BETWEEN 0 AND 30 THEN 1 ELSE 0 END AS bigint)) n0,
            SUM(CAST(CASE WHEN dias BETWEEN 31 AND 60 THEN 1 ELSE 0 END AS bigint)) n1,
            SUM(CAST(CASE WHEN dias BETWEEN 61 AND 90 THEN 1 ELSE 0 END AS bigint)) n2,
            SUM(CAST(CASE WHEN dias>90 THEN 1 ELSE 0 END AS bigint)) n3
          FROM pendientes GROUP BY cliente_id
        ), creditos AS (
          SELECT cliente_id,SUM(vigente-aplicado) credito FROM fuentes GROUP BY cliente_id
        ), fechasPago AS (
          SELECT co.cliente_id,MAX(p.fecha_pago) fecha FROM dbo.pago p
          JOIN dbo.cobranza co ON co.id=p.cobranza_id GROUP BY co.cliente_id
        ), ultimos AS (
          SELECT f.cliente_id,f.fecha,COUNT_BIG(*) pagos,
            SUM(CAST(CASE WHEN r.id IS NULL THEN 0 ELSE 1 END AS bigint)) revertidos
          FROM fechasPago f JOIN dbo.cobranza co ON co.cliente_id=f.cliente_id
          JOIN dbo.pago p ON p.cobranza_id=co.id AND p.fecha_pago=f.fecha
          LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id GROUP BY f.cliente_id,f.fecha
        ), cuentas AS (
          SELECT c.id,c.nombre,c.activo,COALESCE(g.deuda,0) deuda,COALESCE(g.cantidad,0) cantidad,
            g.antigua,g.dias,COALESCE(cr.credito,0) credito,u.fecha ultima,u.pagos,u.revertidos,
            COALESCE(g.t0,0) t0,COALESCE(g.t1,0) t1,COALESCE(g.t2,0) t2,COALESCE(g.t3,0) t3,
            COALESCE(g.n0,0) n0,COALESCE(g.n1,0) n1,COALESCE(g.n2,0) n2,COALESCE(g.n3,0) n3
          FROM alcance c LEFT JOIN agrupados g ON g.cliente_id=c.id
          LEFT JOIN creditos cr ON cr.cliente_id=c.id LEFT JOIN ultimos u ON u.cliente_id=c.id
        ), integridad AS (
          SELECT CASE WHEN EXISTS(SELECT 1 FROM saldos s JOIN alcance c ON c.id=s.cliente_id WHERE s.fallo=1)
            OR EXISTS(SELECT 1 FROM pendientes s JOIN alcance c ON c.id=s.cliente_id WHERE s.dias<0)
            OR EXISTS(SELECT 1 FROM netos n WHERE n.invalido=1 AND
              (EXISTS(SELECT 1 FROM alcance c WHERE c.id=n.guiaCliente OR c.id=n.pagoCliente)))
            OR EXISTS(SELECT 1 FROM fuentes f JOIN alcance c ON c.id=f.cliente_id
              WHERE f.invalido=1 OR f.vigente-f.aplicado<0)
            THEN 1 ELSE 0 END invalido
        )
        """;
    private static final String SUMAS = """
        COUNT_BIG(*) clientes,COALESCE(SUM(deuda),0) deuda,COALESCE(SUM(cantidad),0) cantidad,
        COALESCE(SUM(credito),0) credito,
        COALESCE(SUM(t0),0) t0,COALESCE(SUM(t1),0) t1,COALESCE(SUM(t2),0) t2,COALESCE(SUM(t3),0) t3,
        COALESCE(SUM(n0),0) n0,COALESCE(SUM(n1),0) n1,COALESCE(SUM(n2),0) n2,COALESCE(SUM(n3),0) n3
        """;
    private MapSqlParameterSource parametros(Integer cliente,LocalDate fecha) {
        return new MapSqlParameterSource().addValue("cliente",cliente,Types.INTEGER).addValue("fecha",fecha,Types.DATE);
    }
    public Resultado totales(Integer cliente,LocalDate fecha) {
        return jdbc.queryForObject(BASE+", totales AS (SELECT "+SUMAS+" FROM cuentas WHERE deuda>0) SELECT i.invalido,t.* FROM integridad i CROSS JOIN totales t",
                parametros(cliente,fecha),(r,n)->new Resultado(r.getInt("invalido"),new Totales(r.getLong("clientes"),r.getBigDecimal("deuda"),r.getLong("cantidad"),r.getBigDecimal("credito"),tramos(r))));
    }
    public List<ClienteDeudor> clientes(Integer cliente,LocalDate fecha,Orden orden,long salto,int size) {
        String ordenar=orden==Orden.ANTIGUEDAD?"antigua ASC,deuda DESC,id ASC":"deuda DESC,id ASC";
        return jdbc.query(BASE+"SELECT * FROM cuentas WHERE deuda>0 ORDER BY "+ordenar+" OFFSET :salto ROWS FETCH NEXT :size ROWS ONLY",
                parametros(cliente,fecha).addValue("salto",salto).addValue("size",size),(r,n)->cliente(r));
    }
    public Optional<ClienteDeudor> cliente(Integer cliente,LocalDate fecha) {
        var filas=jdbc.query(BASE+"SELECT * FROM cuentas",parametros(cliente,fecha),(r,n)->cliente(r));
        return filas.stream().findFirst();
    }
    public List<Guia> guias(Integer cliente,LocalDate fecha,long salto,int size) {
        return jdbc.query(BASE+"""
            SELECT p.*,v.numero_guia,v.cantidad_docenas FROM pendientes p JOIN dbo.venta v ON v.id=p.id
            WHERE p.cliente_id=:cliente ORDER BY p.fecha_entrega ASC,p.id ASC
            OFFSET :salto ROWS FETCH NEXT :size ROWS ONLY
            """,parametros(cliente,fecha).addValue("salto",salto).addValue("size",size),
                (r,n)->new Guia(r.getInt("id"),r.getString("numero_guia"),fecha(r,"fecha_entrega"),r.getObject("cantidad_docenas",Integer.class),
                        r.getBigDecimal("obligacion"),r.getBigDecimal("aplicado"),r.getBigDecimal("saldo"),r.getInt("dias"),tramo(r.getInt("dias"))));
    }
    private static Tramo tramo(int dias) { return dias<=30?Tramo.DIAS_0_30:dias<=60?Tramo.DIAS_31_60:dias<=90?Tramo.DIAS_61_90:Tramo.MAS_90; }
    private static LocalDate fecha(ResultSet r,String columna) throws SQLException {
        var f=r.getDate(columna); return f==null?null:f.toLocalDate();
    }
    private static List<ImporteTramo> tramos(ResultSet r) throws SQLException {
        var lista=new ArrayList<ImporteTramo>();
        for(int i=0;i<4;i++) lista.add(new ImporteTramo(Tramo.values()[i],r.getBigDecimal("t"+i),r.getLong("n"+i)));
        return List.copyOf(lista);
    }
    private static ClienteDeudor cliente(ResultSet r) throws SQLException {
        var ultima=fecha(r,"ultima");
        return new ClienteDeudor(r.getInt("id"),r.getString("nombre"),r.getBoolean("activo"),r.getBigDecimal("deuda"),r.getLong("cantidad"),
                r.getBigDecimal("credito"),fecha(r,"antigua"),r.getObject("dias",Integer.class),tramos(r),
                ultima==null?null:new UltimoPagoReal(ultima,r.getLong("pagos"),r.getLong("revertidos")));
    }
}