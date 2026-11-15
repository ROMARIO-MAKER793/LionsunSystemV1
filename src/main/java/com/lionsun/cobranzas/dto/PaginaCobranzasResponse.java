package com.lionsun.cobranzas.dto;
import java.util.List;
public record PaginaCobranzasResponse(List<CobranzaConsultaResponse> content,int page,int size,boolean hasNext) {}