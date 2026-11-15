package com.lionsun.clientes.dto;
import java.util.List;
public record PaginaDeudoresResponse(List<ClienteDeudorResponse> content,int page,int size,boolean hasNext) {}
