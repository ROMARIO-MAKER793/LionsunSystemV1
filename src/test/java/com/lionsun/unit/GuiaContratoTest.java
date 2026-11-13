package com.lionsun.unit;

import com.lionsun.guias.dto.RegistrarGuiaRequest;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class GuiaContratoTest {
 @Test void docenasSonEnterasJsonSinCoerciones() {
  var json=JsonMapper.builder().build();
  for(String valor:new String[]{"1.5","1.0","\"2\"","true","2147483648"})
   assertThrows(Exception.class,()->json.readValue("{\"cantidadDocenas\":"+valor+"}",RegistrarGuiaRequest.class));
  assertEquals(2,json.readValue("{\"cantidadDocenas\":2}",RegistrarGuiaRequest.class).cantidadDocenas());
 }
 @Test void validaNumeroDocenasYCentavos() {
  try(var factory=Validation.buildDefaultValidatorFactory()) {
   var validator=factory.getValidator();
   for(Integer cantidad:new Integer[]{null,0,-1}) {
    assertFalse(validator.validate(new RegistrarGuiaRequest(1,"000123",LocalDate.of(2026,1,1),cantidad,new BigDecimal("100.00"),null,null)).isEmpty());
   }
   for(String numero:new String[]{"123","１２３４５６","000123 ","1234567"}) {
    assertFalse(validator.validate(new RegistrarGuiaRequest(1,numero,LocalDate.of(2026,1,1),1,new BigDecimal("100.00"),null,null)).isEmpty());
   }
   assertFalse(validator.validate(new RegistrarGuiaRequest(1,"000123",LocalDate.of(2026,1,1),1,new BigDecimal("1.001"),null,null)).isEmpty());
   assertTrue(validator.validate(new RegistrarGuiaRequest(1,"000123",LocalDate.of(2026,1,1),1,new BigDecimal("100.00"),null,null)).isEmpty());
  }
 }
}
