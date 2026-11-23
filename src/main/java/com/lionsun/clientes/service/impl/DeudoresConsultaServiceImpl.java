package com.lionsun.clientes.service.impl;
import com.lionsun.clientes.dto.*;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.DeudoresConsultaService;
import java.math.RoundingMode;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
public class DeudoresConsultaServiceImpl implements DeudoresConsultaService {
 private final ClienteRepository clientes;
 private final PlatformTransactionManager transacciones;
 private static final TransactionDefinition SNAPSHOT=new TransactionDefinition() {
  @Override public int getIsolationLevel(){return 4096;} // SQL Server TRANSACTION_SNAPSHOT
  @Override public boolean isReadOnly(){return true;}
  @Override public String getName(){return "consulta-deudores-snapshot";}
 };
 @Override
 public PaginaDeudoresResponse listar(int page,int size) {
  if(page<0 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  if(TransactionSynchronizationManager.isActualTransactionActive())
   throw new IllegalStateException("La consulta debe establecer su transaccion SNAPSHOT completa");
  TransactionStatus estado=null;
  try {
   // JpaTransactionManager prepara JDBC antes del begin y restaura el aislamiento al limpiar.
   estado=transacciones.getTransaction(SNAPSHOT);
   var pagina=consultar(page,size);
   transacciones.commit(estado);
   return pagina;
  } catch(RuntimeException e) {
   if(estado!=null && !estado.isCompleted())transacciones.rollback(estado);
   if(noDisponible(e))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Listado temporalmente no disponible");
   throw e;
  }
 }
 private PaginaDeudoresResponse consultar(int page,int size) {
  var filas=clientes.deudores((long)page*size,size+1);
  var contenido=new ArrayList<ClienteDeudorResponse>();
  if(filas.isEmpty()) throw inconsistencia(); // SQL siempre entrega la fila de integridad global.
  for(var f:filas) {
   if(!Integer.valueOf(0).equals(f.getInvalido())) throw inconsistencia();
   if(f.getClienteId()==null) continue; // Página vacía; conservar validación global.
   if(f.getDeuda()==null || f.getDeuda().signum()<=0 || f.getPendientes()==null || f.getPendientes()<=0) throw inconsistencia();
   try {contenido.add(new ClienteDeudorResponse(f.getClienteId(),f.getNombre(),f.getActivo(),f.getDeuda().setScale(2,RoundingMode.UNNECESSARY),f.getPendientes()));}
   catch(ArithmeticException e) {throw inconsistencia();}
  }
  boolean hasNext=contenido.size()>size;
  return new PaginaDeudoresResponse(java.util.List.copyOf(contenido.subList(0,Math.min(size,contenido.size()))),page,size,hasNext);
 }
 private static boolean noDisponible(Throwable fallo) {
  for(Throwable e=fallo;e!=null;e=e.getCause()) {
   if(e instanceof org.springframework.dao.TransientDataAccessException || e instanceof CannotCreateTransactionException)return true;
   if(e instanceof java.sql.SQLException sql && (sql.getErrorCode()==3951 || sql.getErrorCode()==3952 || sql.getErrorCode()==1205))return true;
  }return false;
 }
 private static ResponseStatusException inconsistencia() {return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);}
}
