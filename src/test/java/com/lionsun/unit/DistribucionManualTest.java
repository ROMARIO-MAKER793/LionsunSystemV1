package com.lionsun.cobranzas.service.impl;
import com.lionsun.cobranzas.dto.*;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class DistribucionManualTest {
 private RegistrarCobranzaRequest request(List<AplicacionManualRequest> lista,ModoDistribucion modo) {
  return new RegistrarCobranzaRequest(1,null,BigDecimal.TEN,MetodoPago.EFECTIVO,LocalDate.of(2026,1,1),null,null,modo,lista);
 }
 private AplicacionManualRequest a(int id,String monto) {return new AplicacionManualRequest(id,new BigDecimal(monto));}
 @Test void ordenYEscalaEquivalentesSeNormalizanIgual() {
  var uno=PagoServiceImpl.normalizarManual(request(List.of(a(3,"7.0"),a(1,"3")),ModoDistribucion.MANUAL),BigDecimal.TEN);
  var dos=PagoServiceImpl.normalizarManual(request(List.of(a(1,"3.00"),a(3,"7.00")),ModoDistribucion.MANUAL),BigDecimal.TEN);
  assertEquals(dos,uno);assertEquals(List.of(a(1,"3.00"),a(3,"7.00")),uno);
 }
 @Test void rechazaDuplicadosNulosVaciosYTotalDistinto() {
  var casos=new ArrayList<List<AplicacionManualRequest>>();casos.add(null);casos.add(List.of());casos.add(Arrays.asList((AplicacionManualRequest)null));
  casos.add(List.of(a(1,"5"),a(1,"5")));casos.add(List.of(a(1,"9")));
  for(var lista:casos)assertEquals(400,assertThrows(ResponseStatusException.class,()->PagoServiceImpl.normalizarManual(request(lista,ModoDistribucion.MANUAL),BigDecimal.TEN)).getStatusCode().value());
 }
 @Test void rechazaCentavosRangoIdsYMontoInvalido() {
  for(var entrada:Arrays.asList(a(1,"0"),a(1,"-1"),a(1,"10.001"),a(1,"100000000000000000.00"),a(0,"10"),new AplicacionManualRequest(null,BigDecimal.TEN),new AplicacionManualRequest(1,null)))
   assertEquals(400,assertThrows(ResponseStatusException.class,()->PagoServiceImpl.normalizarManual(request(List.of(entrada),ModoDistribucion.MANUAL),BigDecimal.TEN)).getStatusCode().value());
 }
 @Test void listaManualNoSeIgnoraEnOtrosModos() {
  for(var modo:Arrays.asList(null,ModoDistribucion.GUIA,ModoDistribucion.FIFO)) {
   assertEquals(400,assertThrows(ResponseStatusException.class,()->PagoServiceImpl.normalizarManual(request(List.of(a(1,"10")),modo),BigDecimal.TEN)).getStatusCode().value());
   assertTrue(PagoServiceImpl.normalizarManual(request(null,modo),BigDecimal.TEN).isEmpty());
  }
 }
}