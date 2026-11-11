package com.lionsun.unit;
import com.lionsun.operaciones.service.ComandoCanonico;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CanonicalCommandTest {
 @Test void normalizationPreservesAccentsAndOptionalNull() {
  assertEquals("Niño",ComandoCanonico.text("  Niño  "));
  assertNull(ComandoCanonico.text("  "));
  assertArrayEquals(ComandoCanonico.hash("CREAR_CLIENTE","Niño",null),
    ComandoCanonico.hash("CREAR_CLIENTE",ComandoCanonico.text(" Niño "),ComandoCanonico.text("")));
 }
 @Test void hashDistinguishesTypesNullsOrderAndTarget() {
  assertEquals(32,ComandoCanonico.hash("a",1).length);
  assertFalse(java.util.Arrays.equals(ComandoCanonico.hash("a",1),ComandoCanonico.hash("a","1")));
  assertFalse(java.util.Arrays.equals(ComandoCanonico.hash("a",1),ComandoCanonico.hash("b",1)));
  assertFalse(java.util.Arrays.equals(ComandoCanonico.hash("a",1,2),ComandoCanonico.hash("a",2,1)));
  assertFalse(java.util.Arrays.equals(ComandoCanonico.hash("a",(Object)null),ComandoCanonico.hash("a","null")));
 }
 @Test void versionOneHashesRemainByteCompatibleAfterPackageMove() {
  var hex=java.util.HexFormat.of();
  assertEquals("7b92f539eef13cad10fb53520e97ab0215aef6ad79f3e32c8b9b7e25431966c6",
    hex.formatHex(ComandoCanonico.hash("CREAR_CLIENTE","Niño",null)));
  assertEquals("9c70e128428884ab23c6384094de8d782e64b29f5c2bd74c46a7a6130babeb80",
    hex.formatHex(ComandoCanonico.hash("EDITAR_CLIENTE",7,2L,"Álvarez",null,"123",null,"Corrección")));
  assertEquals("2b4a30eaafd98ce099149497ddd37ff17fbb67c6b96bd9df8f0e67ffcb9a8c06",
    hex.formatHex(ComandoCanonico.hash("ESTADO_CLIENTE",7,2L,false,"Baja")));
 }
}
