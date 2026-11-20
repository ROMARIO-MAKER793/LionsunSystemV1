package com.lionsun.integration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.Isolated;

/** Condición de clase: la ausencia de propiedad omite el test sin abrir Docker/Spring. */
@Tag("integration")
@Isolated("Un solo SQL Server efímero a la vez")
@EnabledIfSystemProperty(named="lionsun.f6.get.diagnostico",matches="(?i)true")
class ResumenAdministrativoDiagnosticoIT {
    @Test void resumenF6DiagnosticoUnGet() throws Exception {
        var fixture=new LionsunSystemV1ApplicationIT();
        try { fixture.start();fixture.resumenF6DiagnosticoUnGet(); }
        finally { fixture.stop(); }
    }
}
