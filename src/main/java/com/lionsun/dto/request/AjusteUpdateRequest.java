package com.lionsun.dto.request;

import com.lionsun.enums.TipoAjuste;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * Request para actualizar ajuste
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AjusteUpdateRequest {

    private BigDecimal monto;

    private TipoAjuste tipo;

    private String descripcion;
    
   
}