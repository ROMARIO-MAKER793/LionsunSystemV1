package com.lionsun.guias.service;
import com.lionsun.guias.dto.RegistrarGuiaRequest;
public interface GuiaService {
 String registrar(String key,RegistrarGuiaRequest request);
 com.lionsun.guias.dto.GuiaResponse obtener(Integer id);
 com.lionsun.guias.dto.GuiaResponse buscarPorNumero(String numero);
 com.lionsun.guias.dto.PaginaGuiasResponse listarPorCliente(Integer clienteId,int page,int size);
}
