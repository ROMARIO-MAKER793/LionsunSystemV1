package com.lionsun.cobranzas.service;

import com.lionsun.cobranzas.dto.CreditoResponse;
import com.lionsun.cobranzas.dto.MovimientosCreditoResponse;
import java.math.BigDecimal;

public interface CreditoConsultaService {
    CreditoResponse obtener(Integer clienteId, int page, int size);
    BigDecimal total(Integer clienteId);
    MovimientosCreditoResponse movimientos(Integer clienteId, int page, int size);
}
