package com.lionsun.unit;

import com.lionsun.testsupport.ConciliacionFinanciera;
import com.lionsun.testsupport.ConciliacionFinanciera.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.lionsun.testsupport.ConciliacionFinanciera.*;
import static org.junit.jupiter.api.Assertions.*;

class ConciliacionFinancieraTest {
 @Test void anulacionNecesitaReferenciaYCeroNeto() {
  var j=List.of(new Ajuste(1,1,"INICIAL",dinero("100")),new Ajuste(2,1,"ANULACION",dinero("100")));
  assertThrows(AssertionError.class,()->calcular(j,List.of(),List.of(),List.of()));
  comprobar(calcular(j,List.of(),List.of(),List.of(),java.util.Set.of(1)),"0","0");
  assertThrows(AssertionError.class,()->calcular(guia(),List.of(),List.of(),List.of(),java.util.Set.of(1)));
  assertThrows(AssertionError.class,()->calcular(j,List.of(new Pago(1,dinero("10"),false)),List.of(new Aplicacion(1,1,1,1,1,dinero("10"))),List.of(),java.util.Set.of(1)));
 }
 private List<Ajuste> guia() {return List.of(new Ajuste(1,1,"INICIAL",dinero("100")));}
 @Test void detectaUnCentavo() {
  var r=calcular(guia(),List.of(),List.of(),List.of());comprobar(r,"100","0");
  assertThrows(AssertionError.class,()->comprobar(r,"99.99","0"));
 }
 @Test void inicialCargoAbonoNoDuplicanInicial() {
  var r=calcular(List.of(new Ajuste(1,1,"INICIAL",dinero("100")),new Ajuste(2,1,"CORRECCION_CARGO",dinero("10")),new Ajuste(3,1,"CORRECCION_ABONO",dinero("5"))),List.of(),List.of(),List.of());
  comprobar(r,"105","0");assertEquals(dinero("100"),r.guias().get(1).inicial());
 }
 @Test void multiplesCompensacionesNoMultiplicanOriginal() {
  var r=calcular(guia(),List.of(new Pago(1,dinero("80"),false)),List.of(new Aplicacion(1,1,1,1,1,dinero("70"))),List.of(new Compensacion(1,1,dinero("10")),new Compensacion(2,1,dinero("20"))));
  comprobar(r,"60","40");assertEquals(dinero("40"),r.aplicado());
 }
 @Test void revertidoExigeCompensacionCompleta() {
  var p=List.of(new Pago(1,dinero("80"),true));var a=List.of(new Aplicacion(1,1,1,1,1,dinero("70")));
  assertThrows(AssertionError.class,()->calcular(guia(),p,a,List.of()));
  var r=calcular(guia(),p,a,List.of(new Compensacion(1,1,dinero("70"))));comprobar(r,"100","0");
  assertEquals(dinero("0"),r.pagos().get(1).aplicado());assertEquals(dinero("80"),r.revertidos());
 }
 @Test void rechazaSobreaplicacionYReferenciasAjenas() {
  assertThrows(AssertionError.class,()->calcular(guia(),List.of(new Pago(1,dinero("200"),false)),List.of(new Aplicacion(1,1,1,1,1,dinero("100.01"))),List.of()));
  assertThrows(AssertionError.class,()->calcular(guia(),List.of(new Pago(1,dinero("10"),false)),List.of(new Aplicacion(1,1,2,1,1,dinero("1"))),List.of()));
 }
 @Test void rechazaSobrecompensacionYDineroNoExacto() {
  assertThrows(AssertionError.class,()->calcular(guia(),List.of(new Pago(1,dinero("10"),false)),List.of(new Aplicacion(1,1,1,1,1,dinero("5"))),List.of(new Compensacion(1,1,dinero("5.01")))));
  assertThrows(ArithmeticException.class,()->ConciliacionFinanciera.dinero("0.001"));
 }
}
