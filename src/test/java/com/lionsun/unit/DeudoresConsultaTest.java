package com.lionsun.unit;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.impl.DeudoresConsultaServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class DeudoresConsultaTest {
 final ClienteRepository repo=mock(ClienteRepository.class);
 final org.springframework.transaction.PlatformTransactionManager manager=mock(org.springframework.transaction.PlatformTransactionManager.class);
 final org.springframework.transaction.TransactionStatus status=mock(org.springframework.transaction.TransactionStatus.class);
 final DeudoresConsultaServiceImpl service=new DeudoresConsultaServiceImpl(repo,manager);
 @BeforeEach void gestor(){when(manager.getTransaction(any())).thenReturn(status);}
 @AfterEach void limpiar(){TransactionSynchronizationManager.clear();}
 @Test void parametrosYTransaccion(){
  for(int[] p:new int[][]{{-1,20},{0,0},{0,101}})assertEquals(400,assertThrows(ResponseStatusException.class,()->service.listar(p[0],p[1])).getStatusCode().value());
  TransactionSynchronizationManager.setActualTransactionActive(true);
  assertThrows(IllegalStateException.class,()->service.listar(0,20));verifyNoInteractions(repo,manager);
 }
 @Test void vacioEIntegridadGlobal(){
  var fila=mock(ClienteRepository.Deudor.class);when(fila.getClienteId()).thenReturn(null);when(fila.getInvalido()).thenReturn(0);when(repo.deudores(0,21)).thenReturn(List.of(fila));
  assertTrue(service.listar(0,20).content().isEmpty());
  when(fila.getInvalido()).thenReturn(1);assertEquals(500,assertThrows(ResponseStatusException.class,()->service.listar(0,20)).getStatusCode().value());
 }
 @Test void limiteAdicionalYDesplazamientoLong(){
  var fila=mock(ClienteRepository.Deudor.class);when(fila.getInvalido()).thenReturn(0);when(fila.getClienteId()).thenReturn(1);when(fila.getActivo()).thenReturn(true);when(fila.getDeuda()).thenReturn(new BigDecimal("1.25"));when(fila.getPendientes()).thenReturn(1L);
  when(repo.deudores(0,2)).thenReturn(List.of(fila,fila));var p=service.listar(0,1);assertTrue(p.hasNext());assertEquals(1,p.content().size());
  when(repo.deudores(214748364700L,101)).thenReturn(List.of(mock(ClienteRepository.Deudor.class)));
  assertThrows(ResponseStatusException.class,()->service.listar(Integer.MAX_VALUE,100));verify(repo).deudores(214748364700L,101);
 }
}
