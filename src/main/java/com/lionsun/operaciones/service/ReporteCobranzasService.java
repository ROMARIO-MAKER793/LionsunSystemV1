package com.lionsun.operaciones.service;
import java.time.LocalDate;
import com.lionsun.cobranzas.entity.MetodoPago;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.Agrupacion;
public interface ReporteCobranzasService {
    record ArchivoCsv(byte[] contenido, int filas) {}
    ArchivoCsv exportar(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago, Integer cobradorId);
    ReporteCobranzasResponse obtener(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago,
            Integer cobradorId, int page, int size);
    ReporteCobranzasAgrupacionesResponse agrupar(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago,
            Integer cobradorId, Agrupacion agruparPor, int page, int size);
}
