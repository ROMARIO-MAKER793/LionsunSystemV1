package com.lionsun.unit;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository.*;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.*;
import com.lionsun.operaciones.service.impl.*;
import com.lionsun.cobranzas.entity.MetodoPago;
import java.math.BigDecimal;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ExportacionCobranzasTest {
 @org.springframework.context.annotation.Configuration
 @org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
 static class Seguridad {}
 @Test void autorizacionMetodo(){
  try(var ctx=new org.springframework.context.annotation.AnnotationConfigApplicationContext()){
   ctx.register(Seguridad.class);ctx.registerBean(ReporteCobranzasServiceImpl.class,()->s);ctx.refresh();
   var servicio=ctx.getBean(com.lionsun.operaciones.service.ReporteCobranzasService.class);
   for(String rol:List.of("LECTOR","VENDEDOR")){
    org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("fixture","",org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_"+rol)));
    assertThrows(org.springframework.security.access.AccessDeniedException.class,()->servicio.exportar(d,d,null,null,null));
   }
   verifyNoInteractions(repo);
  } finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}
 }
 final ReporteCobranzasRepository repo=mock(ReporteCobranzasRepository.class);
 final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
 final TransactionStatus estado=mock(TransactionStatus.class);
 final ReporteCobranzasServiceImpl s=new ReporteCobranzasServiceImpl(repo,tx,Clock.systemUTC());
 final LocalDate d=LocalDate.of(2026,11,1);
 @BeforeEach void preparar(){when(tx.getTransaction(any())).thenReturn(estado);}
 @Test void rango31YVacio(){when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,BigDecimal.ZERO,BigDecimal.ZERO,0,0));when(repo.eventos(any(),any(),any(),any(),any(),anyLong(),anyInt())).thenReturn(List.of());var a=s.exportar(d,d.plusDays(30),50,MetodoPago.YAPE,7);assertEquals(0,a.filas());assertEquals("\uFEFF"+CsvCobranzas.CABECERA+"\r\n",new String(a.contenido(),StandardCharsets.UTF_8));verify(repo).eventos(d,d.plusDays(30),50,MetodoPago.YAPE,7,0,1001);verify(tx).getTransaction(argThat(t->t.isReadOnly()&&t.getIsolationLevel()==4096));verify(tx).commit(estado);}
 @Test void rango32(){assertEquals(400,assertThrows(ResponseStatusException.class,()->s.exportar(d,d.plusDays(31),null,null,null)).getStatusCode().value());verifyNoInteractions(repo,tx);}
 @Test void rangoInverso(){assertThrows(ResponseStatusException.class,()->s.exportar(d,d.minusDays(1),null,null,null));verifyNoInteractions(repo,tx);}
 @Test void exceso(){when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,BigDecimal.ONE,BigDecimal.ZERO,1001,0));assertEquals(422,assertThrows(ResponseStatusException.class,()->s.exportar(d,d,null,null,null)).getStatusCode().value());verify(repo,never()).eventos(any(),any(),any(),any(),any(),anyLong(),anyInt());verify(tx).rollback(estado);}
 @Test void conjuntoIncompleto(){when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,BigDecimal.ONE,BigDecimal.ZERO,1,0));when(repo.eventos(any(),any(),any(),any(),any(),anyLong(),anyInt())).thenReturn(List.of());assertThrows(ResponseStatusException.class,()->s.exportar(d,d,null,null,null));verify(tx).rollback(estado);}
 @Test void csvLiteralExacto(){var e=new Evento(Tipo.REVERSION_PAGO,1,2,"=HYPERLINK(\"x\")",3,d,d.minusDays(1),MetodoPago.EFECTIVO,new Persona(4,"José;\"Ñ\"\r\n@SUM(1)"),new Persona(5,"+Cobrador"),new Persona(6,"\t=Actor"),7,Instant.EPOCH,new BigDecimal("12345678901234567.89"),new BigDecimal("-12345678901234567.89"),"REVERTIDO","-Referencia");var bytes=CsvCobranzas.generar(List.of(e));assertEquals((byte)0xef,bytes[0]);String csv=new String(bytes,StandardCharsets.UTF_8);assertTrue(csv.contains("\"'José;\"\"Ñ\"\"\r\n@SUM(1)\""));assertTrue(csv.contains(";12345678901234567.89;-12345678901234567.89;"));assertTrue(csv.contains("\"'=HYPERLINK"));assertTrue(csv.contains("\"'\t=Actor\""));assertFalse(csv.contains("E+"));}
 @Test void milExactas(){var persona=new Persona(1,"Prueba");var fila=new Fila(Tipo.INGRESO_PAGO,1,1,"PAGO",1,d,d,MetodoPago.PLIN,persona,persona,persona,1,Instant.EPOCH,BigDecimal.ONE,false,null);when(repo.totales(any(),any(),any(),any(),any())).thenReturn(new Resumen(0,new BigDecimal("1000"),BigDecimal.ZERO,1000,0));when(repo.eventos(any(),any(),any(),any(),any(),anyLong(),anyInt())).thenReturn(Collections.nCopies(1000,fila));assertEquals(1000,s.exportar(d,d,null,null,null).filas());}
}
