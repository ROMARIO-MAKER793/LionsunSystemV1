package com.lionsun.operaciones.service.impl;

import com.lionsun.operaciones.dto.ResumenAdministrativoResponse;
import com.lionsun.operaciones.dto.ResumenAdministrativoResponse.*;
import com.lionsun.operaciones.repository.ResumenAdministrativoRepository;
import com.lionsun.operaciones.service.ResumenAdministrativoService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMINISTRADOR','LECTOR')")
public class ResumenAdministrativoServiceImpl implements ResumenAdministrativoService {
    private final ResumenAdministrativoRepository resumen;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    private static final TransactionDefinition SNAPSHOT = new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "resumen-administrativo-snapshot"; }
    };

    @Override
    public ResumenAdministrativoResponse obtener(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("El resumen debe establecer su transaccion SNAPSHOT completa");
        TransactionStatus estado = null;
        try {
            estado = transacciones.getTransaction(SNAPSHOT);
            var respuesta = construir(desde, hasta);
            transacciones.commit(estado);
            return respuesta;
        } catch (RuntimeException e) {
            if (estado != null && !estado.isCompleted()) transacciones.rollback(estado);
            if (noDisponible(e)) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Resumen temporalmente no disponible");
            if (e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
    }

    private ResumenAdministrativoResponse construir(LocalDate desde, LocalDate hasta) {
        var f = resumen.consultar(desde, hasta);
        if (f == null || !Integer.valueOf(0).equals(f.getInvalido())) throw inconsistencia();
        var deuda = dinero(f.getDeuda());
        var credito = dinero(f.getCredito());
        var aplicado = dinero(f.getAplicadoGuias());
        if (dinero(f.getObligacion()).subtract(aplicado).compareTo(deuda) != 0
                || dinero(f.getAplicadoPagos()).compareTo(aplicado) != 0
                || dinero(f.getDineroVigente()).compareTo(aplicado.add(credito)) != 0)
            throw inconsistencia();
        var inicial = dinero(f.getInicialEntrega());
        var correcciones = dinero(f.getCargosEntrega()).subtract(dinero(f.getAbonosEntrega()));
        var anulaciones = dinero(f.getAnulacionesEntrega());
        var vigente = inicial.add(correcciones).subtract(anulaciones);
        if (vigente.signum() < 0) throw inconsistencia();
        var mi = dinero(f.getInicialPeriodo());
        var mc = dinero(f.getCargosPeriodo());
        var ma = dinero(f.getAbonosPeriodo());
        var mn = dinero(f.getAnulacionesPeriodo());
        var bruto = dinero(f.getBruto());
        var reversiones = dinero(f.getReversiones());
        return new ResumenAdministrativoResponse(new Periodo(desde, hasta),
                new VentasPorEntrega(inicial, correcciones, anulaciones, vigente, cantidad(f.getGuiasEntrega())),
                new MovimientosVentasPeriodo(mi, mc, ma, mn, mi.add(mc).subtract(ma).subtract(mn)),
                new CobranzasPeriodo(bruto, reversiones, bruto.subtract(reversiones)),
                new SaldosActuales(deuda, credito, cantidad(f.getGuiasNoAnuladas()), cantidad(f.getClientesConDeuda())),
                new AnulacionesPeriodo(cantidad(f.getCantidadAnulaciones())), clock.instant(), "America/Lima");
    }

    private static BigDecimal dinero(BigDecimal monto) {
        if (monto == null || monto.signum() < 0) throw inconsistencia();
        try { return monto.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw inconsistencia(); }
    }
    private static long cantidad(Long n) {
        if (n == null || n < 0) throw inconsistencia();
        return n;
    }
    private static boolean noDisponible(Throwable fallo) {
        for (Throwable e = fallo; e != null; e = e.getCause()) {
            if (e instanceof org.springframework.dao.TransientDataAccessException
                    || e instanceof CannotCreateTransactionException) return true;
            if (e instanceof java.sql.SQLException sql
                    && (sql.getErrorCode() == 3951 || sql.getErrorCode() == 3952 || sql.getErrorCode() == 1205)) return true;
        }
        return false;
    }
    private static ResponseStatusException inconsistencia() {
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
