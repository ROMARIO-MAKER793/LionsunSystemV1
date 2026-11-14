package com.lionsun.unit;
import com.lionsun.guias.dto.CorregirGuiaBasicaRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import jakarta.validation.Validation;
import static org.junit.jupiter.api.Assertions.*;
class CorreccionGuiaContratoTest {
 final JsonMapper json=JsonMapper.builder().build();
 @Test void distingueAusenciaNullYValor() {
  var ausente=json.readValue("{}",CorregirGuiaBasicaRequest.class);
  assertFalse(ausente.tieneObservaciones());assertFalse(ausente.tieneFecha());assertFalse(ausente.tieneDocenas());
  var nulo=json.readValue("{\"observaciones\":null,\"fechaEntrega\":null,\"cantidadDocenas\":null}",CorregirGuiaBasicaRequest.class);
  assertTrue(nulo.tieneObservaciones());assertNull(nulo.getObservaciones());
  assertTrue(nulo.tieneFecha());assertNull(nulo.getFechaEntrega());
  assertTrue(nulo.tieneDocenas());assertNull(nulo.getCantidadDocenas());
  var valor=json.readValue("{\"cantidadDocenas\":2,\"fechaEntrega\":\"2026-01-01\",\"observaciones\":\"texto\"}",CorregirGuiaBasicaRequest.class);
  assertEquals(2,valor.getCantidadDocenas());assertEquals("texto",valor.getObservaciones());
 }
 @Test void rechazaFraccionesYExigeVersionMotivo() {
  assertThrows(Exception.class,()->json.readValue("{\"cantidadDocenas\":1.5}",CorregirGuiaBasicaRequest.class));
  try(var factory=Validation.buildDefaultValidatorFactory()) {
   var validator=factory.getValidator();
   assertFalse(validator.validate(json.readValue("{}",CorregirGuiaBasicaRequest.class)).isEmpty());
   assertFalse(validator.validate(json.readValue("{\"version\":0,\"motivo\":\" \"}",CorregirGuiaBasicaRequest.class)).isEmpty());
   assertTrue(validator.validate(json.readValue("{\"version\":0,\"motivo\":\"Correccion\"}",CorregirGuiaBasicaRequest.class)).isEmpty());
  }
 }
}
