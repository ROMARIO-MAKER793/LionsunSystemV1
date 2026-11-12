package com.lionsun.guias.dto;

import com.lionsun.guias.entity.Ajuste;

import com.lionsun.guias.entity.TipoAjuste;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Request para registrar un ajuste en el sistema
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CrearAjusteRequest {

    private BigDecimal monto;

    private TipoAjuste tipo;

    private String descripcion;

    private Integer clienteId;

    private Integer ventaId;
}
