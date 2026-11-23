package com.lionsun.operaciones.dto;
import java.time.*;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
public record ReporteGuiasPendientesResponse(LocalDate fechaConsulta, Instant consultadoEn, String zonaNegocio,
        ClienteDeudor resumenCliente, Pagina<Guia> guias) {}
