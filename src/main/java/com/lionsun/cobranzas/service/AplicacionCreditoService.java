package com.lionsun.cobranzas.service;

import com.lionsun.cobranzas.dto.AplicarCreditoRequest;

public interface AplicacionCreditoService {
 String aplicar(Integer clienteId, String clave, AplicarCreditoRequest request);
}
