package com.lionsun.operaciones.service.impl;

import com.lionsun.configuracion.ConfiguracionBodySecret;
import com.lionsun.operaciones.dto.BodySecretResponse;
import com.lionsun.operaciones.exception.BodySecretNoDisponible;
import com.lionsun.operaciones.repository.*;
import com.lionsun.operaciones.service.BodySecretService;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMINISTRADOR','LECTOR')")
public class BodySecretServiceImpl implements BodySecretService {
    private final ConfiguracionBodySecret configuracion;
    private final BodySecretRepository identidades;
    private final ReporteDeudoresRepository deudores;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    private static final TransactionDefinition SNAPSHOT = new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "body-secret-snapshot"; }
    };

    @Override public BodySecretResponse consultar() {
        var miembros = configuracion.miembrosValidados(); // Sin acceso SQL si no está habilitada/válida.
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Body Secret requiere su transacción SNAPSHOT completa");
        TransactionStatus estado = null;
        try {
            estado = transacciones.getTransaction(SNAPSHOT);
            var instante = clock.instant();
            var fecha = instante.atZone(ZoneId.of("America/Lima")).toLocalDate();
            var filas = identidades.identidades(miembros.stream().map(ConfiguracionBodySecret.Miembro::clienteId).toList());
            if (filas.size() != 4) throw BodySecretNoDisponible.configuracion();
            var porId = new HashMap<Integer, BodySecretRepository.Identidad>();
            for (var fila : filas)
                if (porId.putIfAbsent(fila.id(), fila) != null) throw BodySecretNoDisponible.configuracion();
            // Validar TODO el conjunto antes de calcular cualquiera de sus saldos.
            for (var miembro : miembros) {
                var fila = porId.get(miembro.clienteId());
                if (fila == null || !miembro.documento().equals(fila.documento())
                        || fila.nombre() == null || fila.nombre().isBlank()) throw BodySecretNoDisponible.configuracion();
            }
            var empresas = new ArrayList<BodySecretResponse.Empresa>();
            BigDecimal total = new BigDecimal("0.00");
            for (var miembro : miembros) {
                int id = miembro.clienteId();
                var integridad = deudores.totales(id, fecha);
                if (integridad == null || integridad.invalido() != 0 || integridad.totales() == null) throw inconsistencia();
                var cuenta = deudores.cliente(id, fecha).orElseThrow(BodySecretServiceImpl::inconsistencia);
                var deuda = dinero(cuenta.deudaPendienteTotal());
                if (cuenta.clienteId() != id || deuda.compareTo(dinero(integridad.totales().deudaPendienteTotal())) != 0)
                    throw inconsistencia();
                var fila = porId.get(id);
                empresas.add(new BodySecretResponse.Empresa(id, fila.nombre(), fila.documento(), deuda, dinero(cuenta.creditoDisponible())));
                total = total.add(deuda);
            }
            var respuesta = new BodySecretResponse(ConfiguracionBodySecret.CODIGO, ConfiguracionBodySecret.NOMBRE,
                    "PEN", instante, List.copyOf(empresas), total);
            transacciones.commit(estado);
            return respuesta;
        } catch (RuntimeException e) {
            if (estado != null && !estado.isCompleted()) transacciones.rollback(estado);
            for (Throwable causa = e; causa != null; causa = causa.getCause()) {
                if (causa instanceof org.springframework.dao.TransientDataAccessException || causa instanceof CannotCreateTransactionException
                        || (causa instanceof java.sql.SQLException s && (s.getErrorCode() == 3951 || s.getErrorCode() == 3952 || s.getErrorCode() == 1205)))
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            }
            if (e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
    }

    private static BigDecimal dinero(BigDecimal n) {
        if (n == null || n.signum() < 0) throw inconsistencia();
        try { return n.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw inconsistencia(); }
    }
    private static ResponseStatusException inconsistencia() { return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR); }
}
