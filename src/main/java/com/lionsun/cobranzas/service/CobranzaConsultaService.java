package com.lionsun.cobranzas.service;
import com.lionsun.cobranzas.dto.*;
public interface CobranzaConsultaService {
 PaginaCobranzasResponse listar(Integer clienteId,int page,int size);
 CobranzaConsultaResponse obtener(Integer id);
}