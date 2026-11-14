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
  return new GuiaResponse(v.getId(),v.getNumeroGuia(),v.getCliente().getId(),v.getVendedor().getId(),
   v.getFechaEntrega(),v.getCantidadDocenas(),importe,importe,v.getObservaciones(),v.getOrigen(),v.getVersion(),vigente,pendiente);
 }
}
