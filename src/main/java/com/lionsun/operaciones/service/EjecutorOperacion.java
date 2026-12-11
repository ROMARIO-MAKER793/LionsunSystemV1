package com.lionsun.operaciones.service;

import com.lionsun.operaciones.entity.Operacion;
import com.lionsun.operaciones.repository.OperacionRepository;

import java.security.MessageDigest;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Reservation, business effects, history and receipt share a single transaction. */
@Service
public class EjecutorOperacion {
    private final OperacionRepository operations;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public EjecutorOperacion(OperacionRepository operations, PlatformTransactionManager manager, Clock clock) {
        this.operations = operations;
        this.clock = clock;
        transaction = new TransactionTemplate(manager);
        transaction.setTimeout(30);
    }

    public String execute(Integer actor, String type, String key, byte[] hash, String reason,
                          Function<Operacion, String> effects) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("El ejecutor debe establecer la transaccion completa del comando");
        }
        if (key == null || !key.matches("[!-~]{1,100}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key requiere 1 a 100 caracteres ASCII visibles sin espacios");
        }
        try {
            return transaction.execute(status -> {
                var existing = operations.findByActorIdAndTipoAndClave(actor, type, key);
                if (existing.isPresent()) {
                    return replay(existing.get(), hash);
                }
                switch (type) {
                    case "REGISTRAR_GUIA", "CORREGIR_GUIA_BASICA", "CORREGIR_IMPORTE_GUIA",
                         "REGISTRAR_COBRANZA", "REVERTIR_PAGO", "APLICAR_CREDITO", "ANULAR_GUIA" -> {
                        if (operations.lotesEnCarga() != 0)
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cartera de apertura sigue en carga");
                    }
                    case "REGISTRAR_APERTURA_HISTORICA" -> {
                        if (operations.lotesEnCarga() != 1)
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "No hay un lote de apertura en carga");
                    }
                    default -> { }
                }
                var operation = new Operacion();
                operation.setActorId(actor);
                operation.setTipo(type);
                operation.setClave(key);
                operation.setHuella(hash);
                operation.setMotivo(reason);
                operation.setRegistradoEn(clock.instant().truncatedTo(ChronoUnit.MICROS));
                operation.setRecibo("{}");
                operations.saveAndFlush(operation);

                String receipt = effects.apply(operation);
                operation.setRecibo(receipt);
                operations.flush();
                return receipt;
            });
        } catch (DataIntegrityViolationException collision) {
            // The failed transaction has rolled back. Never query in a rollback-only transaction.
            return transaction.execute(status -> operations.findByActorIdAndTipoAndClave(actor, type, key)
                    .map(operation -> replay(operation, hash))
                    .orElseThrow(() -> collision));
        }
    }

    private String replay(Operacion operation, byte[] hash) {
        if (!MessageDigest.isEqual(operation.getHuella(), hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Clave idempotente utilizada con otro contenido");
        }
        return operation.getRecibo();
    }
}
