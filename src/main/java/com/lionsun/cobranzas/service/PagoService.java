package com.lionsun.cobranzas.service;
import com.lionsun.cobranzas.dto.RegistrarCobranzaRequest;
public interface PagoService { String registrar(String key,RegistrarCobranzaRequest request); }