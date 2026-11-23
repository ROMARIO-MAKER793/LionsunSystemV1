package com.lionsun.operaciones.service.impl;

import com.lionsun.operaciones.dto.ReporteVentasResponse;
import com.lionsun.operaciones.dto.ReporteVentasResponse.*;
import com.lionsun.operaciones.dto.ReporteVentasAgrupacionesResponse;
import com.lionsun.operaciones.repository.ReporteVentasRepository;
import com.lionsun.operaciones.repository.ReporteVentasRepository.*;
import com.lionsun.operaciones.service.ReporteVentasService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMINISTRADOR','LECTOR')")
public class ReporteVentasServiceImpl implements ReporteVentasService {
    private final ReporteVentasRepository reporte;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    private static final TransactionDefinition SNAPSHOT = new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "reporte-ventas-snapshot"; }
    };

    @Override
    public ReporteVentasResponse obtener(LocalDate desde, LocalDate hasta, Integer vendedorId,
            Integer clienteId, Perspectiva perspectiva, int page, int size) {
        validar(desde, hasta, vendedorId, clienteId, perspectiva, page, size);
        return snapshot(() -> {
            var t = totales(desde, hasta, vendedorId, clienteId);
            long cantidad = reporte.contarGuias(desde, hasta, vendedorId, clienteId, perspectiva);
            var filas = reporte.guias(desde, hasta, vendedorId, clienteId, perspectiva, (long) page * size, size);
            return new ReporteVentasResponse(new Periodo(desde, hasta), new Filtros(vendedorId, clienteId),
                    entrega(t.entrega(), t.cantidadEntrega()), movimientos(t.movimientos(), t.cantidadMovimientos()),
                    perspectiva, pagina(filas.stream().map(this::guia).toList(), page, size, cantidad),
                    clock.instant(), "America/Lima");
        });
    }

    @Override
    public ReporteVentasAgrupacionesResponse agrupar(LocalDate desde, LocalDate hasta, Integer vendedorId,
            Integer clienteId, Agrupacion agruparPor, int page, int size) {
        validar(desde, hasta, vendedorId, clienteId, agruparPor, page, size);
        return snapshot(() -> {
            var t = totales(desde, hasta, vendedorId, clienteId);
            long cantidad = reporte.contarGrupos(desde, hasta, vendedorId, clienteId, agruparPor);
            var filas = reporte.grupos(desde, hasta, vendedorId, clienteId, agruparPor, (long) page * size, size);
            var grupos = filas.stream().map(f -> new Grupo(f.id(), nombre(f.id(), f.nombre()),
                    entrega(f.metricas().entrega(), f.metricas().cantidadEntrega()),
                    movimientos(f.metricas().movimientos(), f.metricas().cantidadMovimientos()))).toList();
            return new ReporteVentasAgrupacionesResponse(new Periodo(desde, hasta), new Filtros(vendedorId, clienteId),
                    entrega(t.entrega(), t.cantidadEntrega()), movimientos(t.movimientos(), t.cantidadMovimientos()),
                    agruparPor, pagina(grupos, page, size, cantidad), clock.instant(), "America/Lima");
        });
    }

    private Metricas totales(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente) {
        var t = reporte.totales(desde, hasta, vendedor, cliente);
        if (t == null || t.invalido() != 0) throw inconsistencia();
        return t.metricas();
    }

    private Guia guia(GuiaFila f) {
        var e = entrega(f.acumulados(), 1);
        return new Guia(f.id(), f.numero(), f.clienteId(), f.clienteNombre(), f.vendedorId(),
                nombre(f.vendedorId(), f.vendedorNombre()), f.entrega(), f.docenas(),
                f.anulada() ? "ANULADA" : "VIGENTE", f.fechaAnulacion(),
                new ImportesAcumulados(e.importeInicial(), e.correccionesNetasAcumuladas(),
                        e.anulacionesAcumuladas(), e.importeVigenteActual()),
                movimientos(f.movimientos(), f.ultimaFecha() == null ? 0 : 1), f.ultimaFecha());
    }

    private static String nombre(Integer id, String nombre) {
        if (id == null) return "Sin vendedor asignado";
        if (nombre == null) throw inconsistencia();
        return nombre;
    }
    private static VentasPorEntrega entrega(Importes i, long cantidad) {
        BigDecimal inicial = dinero(i.inicial()), correcciones = dinero(i.cargos()).subtract(dinero(i.abonos()));
        BigDecimal anulaciones = dinero(i.anulaciones()), vigente = inicial.add(correcciones).subtract(anulaciones);
        if (vigente.signum() < 0 || cantidad < 0) throw inconsistencia();
        return new VentasPorEntrega(inicial, correcciones, anulaciones, vigente, cantidad);
    }
    private static MovimientosPeriodo movimientos(Importes i, long cantidad) {
        if (cantidad < 0) throw inconsistencia();
        var inicial = dinero(i.inicial()); var cargos = dinero(i.cargos());
        var abonos = dinero(i.abonos()); var anulaciones = dinero(i.anulaciones());
        return new MovimientosPeriodo(inicial, cargos, abonos, anulaciones,
                inicial.add(cargos).subtract(abonos).subtract(anulaciones), cantidad);
    }
    private static BigDecimal dinero(BigDecimal monto) {
        if (monto == null || monto.signum() < 0) throw inconsistencia();
        try { return monto.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw inconsistencia(); }
    }
    private static <T> Pagina<T> pagina(List<T> contenido, int page, int size, long cantidad) {
        if (cantidad < 0) throw inconsistencia();
        return new Pagina<>(contenido, page, size, cantidad, cantidad / size + (cantidad % size == 0 ? 0 : 1),
                ((long) page + 1) * size < cantidad);
    }
    private static void validar(LocalDate desde, LocalDate hasta, Integer vendedor, Integer cliente,
            Object seleccion, int page, int size) {
        if (desde == null || hasta == null || desde.isAfter(hasta) || seleccion == null
                || (vendedor != null && vendedor <= 0) || (cliente != null && cliente <= 0)
                || page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    private <T> T snapshot(Supplier<T> lectura) {
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("El reporte debe establecer su transaccion SNAPSHOT completa");
        TransactionStatus estado = null;
        try {
            estado = transacciones.getTransaction(SNAPSHOT);
            T respuesta = lectura.get();
            transacciones.commit(estado);
            return respuesta;
        } catch (RuntimeException e) {
            if (estado != null && !estado.isCompleted()) transacciones.rollback(estado);
            if (noDisponible(e)) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Reporte temporalmente no disponible");
            if (e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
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
