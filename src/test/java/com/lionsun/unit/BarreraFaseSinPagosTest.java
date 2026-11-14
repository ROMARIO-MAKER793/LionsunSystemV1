package com.lionsun.unit;
import com.lionsun.guias.service.BarreraFaseSinPagos;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class BarreraFaseSinPagosTest {
 final EntityManagerFactory emf=mock(EntityManagerFactory.class);
 final ListableBeanFactory beans=mock(ListableBeanFactory.class);
 final JdbcTemplate jdbc=mock(JdbcTemplate.class);
 final BarreraFaseSinPagos barrera=new BarreraFaseSinPagos(emf,beans,jdbc);
 @BeforeEach void faseActual() {
  var model=mock(Metamodel.class);when(emf.getMetamodel()).thenReturn(model);
  Set<EntityType<?>> entities=new HashSet<>();
  for(Class<?> type:List.of(com.lionsun.identidad.entity.Usuario.class,com.lionsun.clientes.entity.Cliente.class,
    com.lionsun.operaciones.entity.Operacion.class,com.lionsun.auditoria.entity.HistorialCambio.class,
    com.lionsun.guias.entity.Venta.class,com.lionsun.guias.entity.Ajuste.class)) {
   EntityType<?> entity=mock(EntityType.class);doReturn(type).when(entity).getJavaType();entities.add(entity);
  }
  when(model.getEntities()).thenReturn(entities);
  when(beans.getBeanNamesForType(org.springframework.data.repository.Repository.class)).thenReturn(new String[]{
   "usuarioRepository","clienteRepository","operacionRepository","historialCambioRepository","ventaRepository","ajusteRepository"});
  when(beans.getBeanDefinitionNames()).thenReturn(new String[0]);
  when(jdbc.queryForObject(anyString(),eq(Integer.class))).thenReturn(1);
  when(jdbc.queryForList(anyString(),eq(String.class))).thenReturn(List.of("dbo.usuario","dbo.cliente","dbo.operacion",
   "dbo.historial_cambio","dbo.venta","dbo.ajuste","dbo.flyway_schema_history"));
 }
 @Test void permiteSoloFaseActual() {assertDoesNotThrow(barrera::verificar);}
 @Test void bloqueaMetadatosNoVerificablesOTablaInesperada() {
  when(jdbc.queryForObject(anyString(),eq(Integer.class))).thenReturn(0);
  assertEquals(503,assertThrows(ResponseStatusException.class,barrera::verificar).getStatusCode().value());
  when(jdbc.queryForObject(anyString(),eq(Integer.class))).thenReturn(1);
  when(jdbc.queryForList(anyString(),eq(String.class))).thenReturn(List.of("dbo.pago"));
  assertEquals(503,assertThrows(ResponseStatusException.class,barrera::verificar).getStatusCode().value());
  when(jdbc.queryForList(anyString(),eq(String.class))).thenThrow(new IllegalStateException("detalle sintetico"));
  assertNull(assertThrows(ResponseStatusException.class,barrera::verificar).getReason());
 }
 @Test void bloqueaComposicionActivaIncompatible() {
  when(beans.getBeanNamesForType(org.springframework.data.repository.Repository.class)).thenReturn(new String[]{"pagoRepository"});
  assertEquals(503,assertThrows(ResponseStatusException.class,barrera::verificar).getStatusCode().value());
 }
}
