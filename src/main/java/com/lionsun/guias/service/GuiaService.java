package com.lionsun.guias.service;
import com.lionsun.guias.dto.RegistrarGuiaRequest;
public interface GuiaService {
 java.util.List<com.lionsun.guias.dto.GuiaResponse> bloquearParaCobro(Integer clienteId);
 String corregirImporte(Integer id,String key,com.lionsun.guias.dto.CorregirImporteGuiaRequest request);
 String registrar(String key,RegistrarGuiaRequest request);
 String corregir(Integer id,String key,com.lionsun.guias.dto.CorregirGuiaBasicaRequest request);
 com.lionsun.guias.dto.GuiaResponse obtener(Integer id);
 com.lionsun.guias.dto.GuiaResponse buscarPorNumero(String numero);
 com.lionsun.guias.dto.PaginaGuiasResponse listarPorCliente(Integer clienteId,int page,int size);
}
