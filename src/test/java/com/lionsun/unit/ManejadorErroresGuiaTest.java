package com.lionsun.unit;

import com.lionsun.guias.controller.ManejadorErroresGuia;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

class ManejadorErroresGuiaTest {
 private final ManejadorErroresGuia handler=new ManejadorErroresGuia();
 private void comprobar(String name,int code,String state,int status) {
  var sql=new SQLException("detalle sintetico interno",state,code);
  var violation=new ConstraintViolationException("SQL sintetico",sql,name);
  var response=handler.conflicto(new DataIntegrityViolationException("fallo",new RuntimeException(violation)));
  assertEquals(status,response.getStatusCode().value());
  assertNull(response.getBody());
 }
 @Test void duplicadoIdentificadoPorNombreYCodigo() {
  comprobar("uq_venta_numero",2627,"23000",409);
  comprobar("uq_venta_numero",2601,"23000",409);
 }
 @Test void noConfundeOtrasRestriccionesNiErroresGenericos() {
  comprobar("ck_auditoria",547,"23000",500);
  comprobar("ck_recibo",547,"23000",500);
  comprobar("otra_unique",2627,"23000",500);
  comprobar(null,2627,"23000",500);
  comprobar("uq_venta_numero",547,"23000",500);
  comprobar("uq_venta_numero",2627,"otro",500);
  assertEquals(500,handler.conflicto(new DataIntegrityViolationException("uq_venta_numero")).getStatusCode().value());
  assertEquals(500,handler.conflicto(new DataIntegrityViolationException("fallo",
    new SQLException("uq_venta_numero","23000",2627))).getStatusCode().value());
 }
}
