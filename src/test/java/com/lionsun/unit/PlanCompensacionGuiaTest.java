package com.lionsun.unit;
import com.lionsun.guias.service.impl.PlanCompensacionGuia;
import com.lionsun.guias.service.impl.PlanCompensacionGuia.Aplicacion;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlanCompensacionGuiaTest {
 private static BigDecimal m(String n){return new BigDecimal(n);}
 private Aplicacion a(int id,int op,int sec,String instante,String monto,String compensado){return new Aplicacion(id,id,op,sec,Instant.parse(instante),m(monto),m(compensado));}
 @Test void prioridadTecnicaNoDependeDelIdNiDeFechaDePago(){
  var filas=List.of(a(99,9,1,"2026-01-01T00:00:00Z","60.00","0.00"),a(1,1,1,"2026-02-01T00:00:00Z","40.00","0.00"));
  var r=PlanCompensacionGuia.calcular(filas,m("100.00"),m("50.00"));
  assertEquals(List.of(1,99),r.stream().map(x->x.aplicacionId()).toList());assertEquals(m("10.00"),r.get(1).monto());
 }
 @Test void desempatesOperacionSecuenciaId(){
  var filas=List.of(a(9,1,1,"2026-01-01T00:00:00Z","10.00","0.00"),a(3,2,1,"2026-01-01T00:00:00Z","10.00","0.00"),a(2,2,2,"2026-01-01T00:00:00Z","10.00","0.00"),a(4,2,2,"2026-01-01T00:00:00Z","10.00","0.00"));
  assertEquals(List.of(4,2,3,9),PlanCompensacionGuia.calcular(filas,m("40.00"),m("0.01")).stream().map(x->x.aplicacionId()).toList());
 }
 @Test void descuentaCompensacionesYOmitenCeros(){
  var filas=List.of(a(1,1,1,"2026-01-01T00:00:00Z","30.00","10.00"),a(2,2,1,"2026-02-01T00:00:00Z","50.00","50.00"));
  var r=PlanCompensacionGuia.calcular(filas,m("20.00"),m("19.99"));assertEquals(1,r.size());assertEquals(m("0.01"),r.getFirst().monto());
  assertTrue(PlanCompensacionGuia.calcular(filas,m("20.00"),m("30.00")).isEmpty());
 }
 @Test void rechazaInconsistenciasAntesDeLiberar(){
  var filas=List.of(a(1,1,1,"2026-01-01T00:00:00Z","30.00","31.00"));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->PlanCompensacionGuia.calcular(filas,m("0.00"),m("10.00")));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->PlanCompensacionGuia.calcular(List.of(),m("0.01"),m("10.00")));
 }
}
