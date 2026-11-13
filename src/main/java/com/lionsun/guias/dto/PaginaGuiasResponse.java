package com.lionsun.guias.dto;
import java.util.List;
public record PaginaGuiasResponse(List<GuiaResponse> content,int page,int size,boolean hasNext) {}
