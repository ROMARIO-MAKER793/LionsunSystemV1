package com.lionsun.operaciones.service.impl;
import com.lionsun.guias.entity.TipoAjuste;
import com.lionsun.operaciones.dto.MovimientosGuiasClienteResponse;
import com.lionsun.operaciones.dto.MovimientosGuiasClienteResponse.*;
import com.lionsun.operaciones.repository.MovimientosGuiasClienteRepository;
import com.lionsun.operaciones.service.MovimientosGuiasClienteService;
import java.math.*;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMINISTRADOR','LECTOR')")
public class MovimientosGuiasClienteServiceImpl implements MovimientosGuiasClienteService {
    private final MovimientosGuiasClienteRepository movimientos;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    private static final TransactionDefinition SNAPSHOT=new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "movimientos-guias-cliente-snapshot"; }
    };
    @Override public MovimientosGuiasClienteResponse listar(Integer clienteId,Integer guiaId,int page,int size) {
        if(clienteId==null || clienteId<=0 || (guiaId!=null && guiaId<=0) || page<0 || size<1 || size>100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        if(TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("El historial requiere su transaccion SNAPSHOT completa");
        TransactionStatus estado=null;
        try {
            estado=transacciones.getTransaction(SNAPSHOT);
            if(!movimientos.existeCliente(clienteId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            var resumen=movimientos.resumen(clienteId,guiaId);
            if(resumen==null || resumen.invalido()!=0 || resumen.cantidad()<0) throw inconsistencia();
            var filas=movimientos.movimientos(clienteId,guiaId,(long)page*size,size);
            var contenido=filas.stream().map(this::mapear).toList();
            long cantidad=resumen.cantidad();
            var respuesta=new MovimientosGuiasClienteResponse(clienteId,new Filtros(guiaId),
                    new Pagina(contenido,page,size,cantidad,cantidad/size+(cantidad%size==0?0:1),((long)page+1)*size<cantidad),
                    clock.instant(),"America/Lima");
            transacciones.commit(estado); return respuesta;
        } catch(RuntimeException e) {
            if(estado!=null && !estado.isCompleted()) transacciones.rollback(estado);
            for(Throwable c=e;c!=null;c=c.getCause()) {
                if(c instanceof org.springframework.dao.TransientDataAccessException || c instanceof CannotCreateTransactionException
                        || (c instanceof java.sql.SQLException s && (s.getErrorCode()==3951 || s.getErrorCode()==3952 || s.getErrorCode()==1205)))
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Historial temporalmente no disponible");
            }
            if(e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
    }
    private Movimiento mapear(MovimientosGuiasClienteRepository.Fila f) {
        if(f.monto()==null || f.monto().signum()<=0) throw inconsistencia();
        BigDecimal monto;
        try { monto=f.monto().setScale(2,RoundingMode.UNNECESSARY); } catch(ArithmeticException e) { throw inconsistencia(); }
        TipoAjuste tipo;
        try { tipo=TipoAjuste.valueOf(f.tipo()); } catch(IllegalArgumentException | NullPointerException e) { throw inconsistencia(); }
        var variacion=switch(tipo) { case INICIAL,APERTURA_HISTORICA,CORRECCION_CARGO -> monto; case CORRECCION_ABONO,ANULACION -> monto.negate(); };
        return new Movimiento(f.ajusteId(),tipo,f.guiaId(),f.numeroGuia(),monto,variacion,f.fecha(),f.operacionId(),
                f.tipoOperacion(),f.secuencia(),new Actor(f.actorId(),f.actorNombre()),f.registradoEn(),f.motivo());
    }
    private static ResponseStatusException inconsistencia() { return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR); }
}
