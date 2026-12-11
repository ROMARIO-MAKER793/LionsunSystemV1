package com.lionsun.guias.mapper;
import com.lionsun.guias.dto.GuiaResponse;
import com.lionsun.guias.entity.Venta;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;
@Component
public class GuiaMapper {
 public GuiaResponse toResponse(Venta v,BigDecimal importe) {
  return toResponse(v,importe,importe);
 }
 public GuiaResponse toResponse(Venta v,BigDecimal importe,BigDecimal vigente) {
  return toResponse(v,importe,vigente,vigente);
 }
 public GuiaResponse toResponse(Venta v,BigDecimal importe,BigDecimal vigente,BigDecimal pendiente) {
  boolean historica = v.getOrigen() == com.lionsun.guias.entity.OrigenVenta.HISTORICA;
  return new GuiaResponse(v.getId(),v.getNumeroGuia(),v.getCliente().getId(),
   v.getVendedor()==null?null:v.getVendedor().getId(),v.getFechaEntrega(),v.getCantidadDocenas(),
   historica?v.getImporteOriginalDocumentado():importe,importe,v.getObservaciones(),v.getOrigen(),v.getVersion(),
   vigente,pendiente,"VIGENTE",null,null,
   historica?new GuiaResponse.Apertura(v.getFechaCorte(),v.getPagoPrevioDocumentado()):null);
 }
}
