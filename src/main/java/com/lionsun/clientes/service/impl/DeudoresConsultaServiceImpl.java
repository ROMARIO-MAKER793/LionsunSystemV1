package com.lionsun.clientes.service.impl;
import com.lionsun.clientes.dto.*;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.DeudoresConsultaService;
import java.math.RoundingMode;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR')")
public class DeudoresConsultaServiceImpl implements DeudoresConsultaService {
 private final ClienteRepository clientes;
 @Override @Transactional(readOnly=true,isolation=Isolation.SERIALIZABLE)
 public PaginaDeudoresResponse listar(int page,int size) {
  if(page<0 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  // No aceptar silenciosamente una transacción exterior de aislamiento más débil.
  if(!Integer.valueOf(java.sql.Connection.TRANSACTION_SERIALIZABLE).equals(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel()))
   throw new IllegalStateException("La consulta requiere su transaccion SERIALIZABLE");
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
 private static ResponseStatusException inconsistencia() {return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);}
}
