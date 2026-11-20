package com.lionsun.unit;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;

/** Configuración pública real y sonda Jupiter sin recursos HTTP/SQL. Sin clases internas. */
class OptInDiagnosticoF6Test {
    private static EnabledIfSystemProperty configuracionReal() throws ClassNotFoundException {
        return Class.forName("com.lionsun.integration.ResumenAdministrativoDiagnosticoIT",false,
                OptInDiagnosticoF6Test.class.getClassLoader()).getAnnotation(EnabledIfSystemProperty.class);
    }
    @Test void configuracionPublicaDelDiagnostico() throws Exception {
        var condicion=configuracionReal();assertNotNull(condicion);
        assertEquals("lionsun.f6.get.diagnostico",condicion.named());
        assertTrue("true".matches(condicion.matches()));
        assertFalse("false".matches(condicion.matches()));
        assertFalse("".matches(condicion.matches()));
    }
    @Nested
    @EnabledIfSystemProperty(named="lionsun.f6.get.diagnostico",matches="(?i)true")
    class HabilitacionSinRecursos {
        @Test void jupiterEjecutaConLaPropiedadJvmExplicita() throws Exception {
            var real=configuracionReal();
            var sonda=HabilitacionSinRecursos.class.getAnnotation(EnabledIfSystemProperty.class);
            assertEquals(real.named(),sonda.named());assertEquals(real.matches(),sonda.matches());
            assertEquals("true",System.getProperty(real.named()));
        }
    }
}
