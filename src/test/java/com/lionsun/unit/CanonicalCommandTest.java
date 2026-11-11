package com.lionsun.unit;
import com.lionsun.f2.CanonicalCommand;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CanonicalCommandTest {
 @Test void normalizationPreservesAccentsAndOptionalNull() {
  assertEquals("Niño",CanonicalCommand.text("  Niño  "));
  assertNull(CanonicalCommand.text("  "));
  assertArrayEquals(CanonicalCommand.hash("CREAR_CLIENTE","Niño",null),
    CanonicalCommand.hash("CREAR_CLIENTE",CanonicalCommand.text(" Niño "),CanonicalCommand.text("")));
 }
 @Test void hashDistinguishesTypesNullsOrderAndTarget() {
  assertEquals(32,CanonicalCommand.hash("a",1).length);
  assertFalse(java.util.Arrays.equals(CanonicalCommand.hash("a",1),CanonicalCommand.hash("a","1")));
  assertFalse(java.util.Arrays.equals(CanonicalCommand.hash("a",1),CanonicalCommand.hash("b",1)));
  assertFalse(java.util.Arrays.equals(CanonicalCommand.hash("a",1,2),CanonicalCommand.hash("a",2,1)));
  assertFalse(java.util.Arrays.equals(CanonicalCommand.hash("a",(Object)null),CanonicalCommand.hash("a","null")));
 }
}