package com.lionsun.operaciones.dto;

import com.lionsun.guias.entity.TipoAjuste;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record MovimientosGuiasClienteResponse(Integer clienteId, Filtros filtros,
        Pagina movimientos, Instant consultadoEn, String zonaNegocio) {
    public record Filtros(Integer guiaId) {}
    public record Actor(Integer id, String nombre) {}
    public record Movimiento(Integer ajusteId, TipoAjuste tipo, Integer guiaId, String numeroGuia,
            BigDecimal monto, BigDecimal variacionObligacion, LocalDate fechaEfectiva,
            Integer operacionId, String tipoOperacion, Integer secuencia, Actor actor,
            Instant registradoEn, String motivo) {}
    public record Pagina(List<Movimiento> contenido, int page, int size, long totalElementos,
            long totalPaginas, boolean hasNext) {}
}
