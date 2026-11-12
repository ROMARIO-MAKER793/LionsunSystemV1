package com.lionsun.guias.dto;

import com.lionsun.guias.entity.Ajuste;

import com.lionsun.guias.entity.TipoAjuste;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Response de ajuste hacia frontend
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AjusteResponse {

    private Integer id;

    private BigDecimal monto;

    private TipoAjuste tipo;

    private String descripcion;

    private Integer clienteId;

    private Integer ventaId;
}
