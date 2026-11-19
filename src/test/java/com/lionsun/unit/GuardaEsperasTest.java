package com.lionsun.unit;

import com.lionsun.testsupport.GuardaEsperas;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class GuardaEsperasTest {

    @Test void detecta10001SinMonitorConservaPrimeraYDetieneCarreraConLimpieza() throws Exception {
        var reloj=new AtomicLong();var carreraSiguiente=new AtomicBoolean();var limpieza=new AtomicBoolean();
        var diagnostico=new GuardaEsperas(reloj::get);
        // Guarda sin monitor, SQL, red, archivos ni ejecutores.
        AssertionError fallo=assertThrows(AssertionError.class,()-> {
            try(diagnostico) {
                try(var etapa=diagnostico.etapa("primera-lenta")) {
                    reloj.addAndGet(TimeUnit.MILLISECONDS.toNanos(10_001));
                }
                String primera=diagnostico.primeraIncidencia();
                assertNotNull(primera);assertTrue(primera.contains("duracionMs=10001"));
                try(var etapa=diagnostico.etapa("segunda-lenta")) {
                    reloj.addAndGet(TimeUnit.MILLISECONDS.toNanos(20_000));
                }
                try(var etapa=diagnostico.etapa("rapida")) {reloj.incrementAndGet();}
                assertEquals(primera,diagnostico.primeraIncidencia());
                diagnostico.exigirSinEsperas();
                carreraSiguiente.set(true);
            } finally {limpieza.set(true);}
        });
        assertTrue(fallo.getMessage().startsWith("Verificacion detenida:"));
        assertFalse(carreraSiguiente.get());assertTrue(limpieza.get());assertTrue(diagnostico.recursosCerrados());
        assertThrows(AssertionError.class,diagnostico::exigirSinEsperas);
    }

    @ParameterizedTest @ValueSource(longs={0,9999})
    void dentroDelLimitePermiteContinuar(long ms) throws Exception {
        var reloj=new AtomicLong();
        try(var d=new GuardaEsperas(reloj::get)) {
            try(var etapa=d.etapa("normal")) {reloj.addAndGet(TimeUnit.MILLISECONDS.toNanos(ms));}
            assertNull(d.primeraIncidencia());assertDoesNotThrow(d::exigirSinEsperas);
        }
    }

    @Test void limiteExactoConservaSemanticaExistente() throws Exception {
        var reloj=new AtomicLong();
        try(var d=new GuardaEsperas(reloj::get)) {
            try(var etapa=d.etapa("limite")) {reloj.set(TimeUnit.MILLISECONDS.toNanos(10_000));}
            assertThrows(AssertionError.class,d::exigirSinEsperas);
        }
    }

    @Test void excepcionPreviaNoSeOcultaAlCerrarEtapaLenta() throws Exception {
        var reloj=new AtomicLong();var previo=new IllegalStateException("Fallo controlado del fixture");
        var d=new GuardaEsperas(reloj::get);
        var recibido=assertThrows(IllegalStateException.class,()-> {
            try(d) {
                try(var etapa=d.etapa("fallida")) {
                    reloj.set(TimeUnit.MILLISECONDS.toNanos(10_001));throw previo;
                }
            }
        });
        assertSame(previo,recibido);assertNotNull(d.primeraIncidencia());assertTrue(d.recursosCerrados());
    }
}
