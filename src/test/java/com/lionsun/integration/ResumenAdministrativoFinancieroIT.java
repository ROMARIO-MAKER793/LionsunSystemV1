package com.lionsun.integration;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;

/** Reutiliza el escenario; cada método posee base, contexto, cliente HTTP y guarda nuevos. */
@Tag("integration")
@Isolated("Un solo SQL Server efímero a la vez")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResumenAdministrativoFinancieroIT {
    private boolean incidente;

    @Test void resumenF6CierreFinancieroPendiente() throws Exception { ejecutar(false); }
    @Test void resumenF6ConciliacionComplementariaDeudores() throws Exception { ejecutar(true); }

    private void ejecutar(boolean deudores) throws Exception {
        Assumptions.assumeFalse(incidente,"Selección detenida por el primer incidente; sin reintentos");
        try { new LionsunSystemV1ApplicationIT().ejecutarCierreF6Aislado(deudores); }
        catch(Exception | Error fallo) { incidente=true;throw fallo; }
    }
}
