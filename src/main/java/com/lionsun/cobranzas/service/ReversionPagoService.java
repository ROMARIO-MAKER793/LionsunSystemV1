package com.lionsun.cobranzas.service;
import com.lionsun.cobranzas.dto.RevertirPagoRequest;
public interface ReversionPagoService { String revertir(Integer pagoId,String key,RevertirPagoRequest request); }
