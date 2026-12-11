package com.lionsun.guias.service;
import com.lionsun.guias.dto.RegistrarGuiaRequest;
public interface GuiaService {
 record LoteApertura(Integer id, java.time.LocalDate fechaCorte, String estado) {}
 LoteApertura loteApertura();
 String registrarApertura(String key,com.lionsun.guias.dto.RegistrarAperturaHistoricaRequest request);
 java.util.List<com.lionsun.guias.dto.GuiaResponse> bloquearParaCobro(Integer clienteId);
 java.util.List<com.lionsun.guias.dto.GuiaResponse> bloquearSeleccionParaCobro(Integer clienteId,java.util.List<Integer> ids);
 String corregirImporte(Integer id,String key,com.lionsun.guias.dto.CorregirImporteGuiaRequest request);
 String registrar(String key,RegistrarGuiaRequest request);
 String corregir(Integer id,String key,com.lionsun.guias.dto.CorregirGuiaBasicaRequest request);
 com.lionsun.guias.dto.GuiaResponse obtener(Integer id);
 com.lionsun.guias.dto.GuiaResponse buscarPorNumero(String numero);
 com.lionsun.guias.dto.PaginaGuiasResponse listarPorCliente(Integer clienteId,int page,int size);
}
