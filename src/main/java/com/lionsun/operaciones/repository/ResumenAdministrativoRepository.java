package com.lionsun.operaciones.repository;

import com.lionsun.operaciones.entity.Operacion;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Proyección global sin grafos JPA, puertas de cliente ni consultas por cuenta. */
public interface ResumenAdministrativoRepository extends Repository<Operacion, Integer> {
    interface Resumen {
        Integer getInvalido();
        BigDecimal getInicialEntrega(); BigDecimal getCargosEntrega(); BigDecimal getAbonosEntrega();
        BigDecimal getAnulacionesEntrega(); Long getGuiasEntrega();
        BigDecimal getInicialPeriodo(); BigDecimal getCargosPeriodo(); BigDecimal getAbonosPeriodo();
        BigDecimal getAnulacionesPeriodo(); Long getCantidadAnulaciones();
        BigDecimal getBruto(); BigDecimal getReversiones();
        BigDecimal getDeuda(); BigDecimal getCredito();
        Long getGuiasNoAnuladas(); Long getClientesConDeuda();
        BigDecimal getObligacion(); BigDecimal getAplicadoGuias();
        BigDecimal getAplicadoPagos(); BigDecimal getDineroVigente();
    }

    // SUM(decimal) produce decimal(38,s). Reducir explícitamente a (35,2) ANTES
    // de restar preserva centavos: (38,2)-(38,2) puede perder escala en SQL Server.
    @Query(value = """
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
          SELECT a.venta_id,a.pago_id, CAST(a.monto_aplicado-COALESCE(c.monto,0) AS decimal(35,2)) neto,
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
          SELECT v.id,v.cliente_id,v.fecha_entrega,v.operacion_anulacion_id,v.origen,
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
          SELECT p.id,p.monto,COALESCE(a.aplicado,CAST(0 AS decimal(35,2))) aplicado,
            CAST(CASE WHEN r.id IS NULL THEN p.monto ELSE 0 END AS decimal(35,2)) vigente,
            CASE WHEN p.monto<=0 OR a.aplicado<0 OR a.aplicado>p.monto
              OR (r.id IS NOT NULL AND (COALESCE(a.aplicado,0)<>0 OR o.tipo IS NULL OR o.tipo<>'REVERTIR_PAGO'))
              THEN 1 ELSE 0 END invalido
          FROM dbo.pago p LEFT JOIN porPago a ON a.pago_id=p.id
          LEFT JOIN dbo.reversion_pago r ON r.pago_id=p.id LEFT JOIN dbo.operacion o ON o.id=r.operacion_id
        ), entrega AS (
          SELECT COALESCE(SUM(inicial),0) inicial,COALESCE(SUM(cargos),0) cargos,
            COALESCE(SUM(abonos),0) abonos,COALESCE(SUM(anulacion),0) anulaciones,COUNT_BIG(*) cantidad
          FROM saldos WHERE origen='NUEVA' AND fecha_entrega BETWEEN :desde AND :hasta
        ), movimientos AS (
          SELECT COALESCE(SUM(CASE WHEN a.tipo='INICIAL' AND v.origen='NUEVA' THEN a.monto ELSE 0 END),0) inicial,
            COALESCE(SUM(CASE WHEN a.tipo='CORRECCION_CARGO' AND v.origen='NUEVA' THEN a.monto ELSE 0 END),0) cargos,
            COALESCE(SUM(CASE WHEN a.tipo='CORRECCION_ABONO' AND v.origen='NUEVA' THEN a.monto ELSE 0 END),0) abonos,
            COALESCE(SUM(CASE WHEN a.tipo='ANULACION' AND v.origen='NUEVA' THEN a.monto ELSE 0 END),0) anulaciones,
            COALESCE(SUM(CAST(CASE WHEN a.tipo='ANULACION' THEN 1 ELSE 0 END AS bigint)),0) cantidad
          FROM dbo.ajuste a JOIN dbo.venta v ON v.id=a.venta_id
          WHERE a.fecha_efectiva BETWEEN :desde AND :hasta
        )
        SELECT CASE WHEN EXISTS(SELECT 1 FROM saldos WHERE fallo=1)
            OR EXISTS(SELECT 1 FROM netos WHERE invalido=1)
            OR EXISTS(SELECT 1 FROM fuentes WHERE invalido=1 OR vigente-aplicado<0)
            OR EXISTS(SELECT 1 FROM clientes WHERE deuda<0) THEN 1 ELSE 0 END invalido,
          e.inicial inicialEntrega,e.cargos cargosEntrega,e.abonos abonosEntrega,e.anulaciones anulacionesEntrega,
          e.cantidad guiasEntrega,m.inicial inicialPeriodo,m.cargos cargosPeriodo,m.abonos abonosPeriodo,
          m.anulaciones anulacionesPeriodo,m.cantidad cantidadAnulaciones,
          (SELECT COALESCE(SUM(monto),0) FROM dbo.pago WHERE fecha_pago BETWEEN :desde AND :hasta) bruto,
          (SELECT COALESCE(SUM(p.monto),0) FROM dbo.reversion_pago r JOIN dbo.pago p ON p.id=r.pago_id
            WHERE r.fecha_efectiva BETWEEN :desde AND :hasta) reversiones,
          (SELECT COALESCE(SUM(saldo),0) FROM saldos) deuda,
          (SELECT COALESCE(SUM(vigente-aplicado),0) FROM fuentes) credito,
          (SELECT COUNT_BIG(*) FROM saldos WHERE operacion_anulacion_id IS NULL) guiasNoAnuladas,
          (SELECT COUNT_BIG(*) FROM clientes WHERE deuda>0) clientesConDeuda,
          (SELECT COALESCE(SUM(obligacion),0) FROM saldos) obligacion,
          (SELECT COALESCE(SUM(aplicado),0) FROM saldos) aplicadoGuias,
          (SELECT COALESCE(SUM(aplicado),0) FROM fuentes) aplicadoPagos,
          (SELECT COALESCE(SUM(vigente),0) FROM fuentes) dineroVigente
        FROM entrega e CROSS JOIN movimientos m
        """, nativeQuery = true)
    Resumen consultar(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
