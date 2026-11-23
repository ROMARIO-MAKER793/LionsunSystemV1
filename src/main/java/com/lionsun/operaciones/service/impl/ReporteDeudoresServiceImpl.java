package com.lionsun.operaciones.service.impl;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteDeudoresResponse.*;
import com.lionsun.operaciones.repository.ReporteDeudoresRepository;
import com.lionsun.operaciones.service.ReporteDeudoresService;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMINISTRADOR','LECTOR')")
public class ReporteDeudoresServiceImpl implements ReporteDeudoresService {
    private final ReporteDeudoresRepository reporte;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    private static final TransactionDefinition SNAPSHOT=new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "reporte-deudores-snapshot"; }
    };
    @Override public ReporteDeudoresResponse listar(Integer clienteId,Orden orden,int page,int size) {
        validar(clienteId,page,size);
        if(orden==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return snapshot(()->{
            var instante=clock.instant(); var fecha=instante.atZone(ZoneId.of("America/Lima")).toLocalDate();
            var t=totales(clienteId,fecha);
            var filas=reporte.clientes(clienteId,fecha,orden,(long)page*size,size);
            filas.forEach(f->validarCliente(f,fecha));
            return new ReporteDeudoresResponse(fecha,instante,"America/Lima",new Filtros(clienteId),orden,t,
                    pagina(filas,page,size,t.cantidadClientesDeudores()));
        });
    }
    @Override public ReporteGuiasPendientesResponse guias(Integer clienteId,int page,int size) {
        validar(clienteId,page,size);
        if(clienteId==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return snapshot(()->{
            var instante=clock.instant(); var fecha=instante.atZone(ZoneId.of("America/Lima")).toLocalDate();
            totales(clienteId,fecha); // Integridad de toda la cuenta, incluso fuera de página/sin deuda.
            var cliente=reporte.cliente(clienteId,fecha).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
            validarCliente(cliente,fecha);
            var filas=reporte.guias(clienteId,fecha,(long)page*size,size);
            for(var g:filas) {
                if(dinero(g.saldoPendiente()).signum()<=0 || g.diasAntiguedad()<0
                        || ChronoUnit.DAYS.between(g.fechaEntrega(),fecha)!=g.diasAntiguedad()
                        || dinero(g.importeVigente()).subtract(dinero(g.aplicadoNeto())).compareTo(g.saldoPendiente())!=0)
                    throw inconsistencia();
            }
            return new ReporteGuiasPendientesResponse(fecha,instante,"America/Lima",cliente,
                    pagina(filas,page,size,cliente.cantidadGuiasPendientes()));
        });
    }
    private Totales totales(Integer cliente,LocalDate fecha) {
        var r=reporte.totales(cliente,fecha);
        if(r==null || r.invalido()!=0) throw inconsistencia();
        var t=r.totales();
        if(t.cantidadClientesDeudores()<0) throw inconsistencia();
        dinero(t.creditoDisponibleClientesDeudores());
        validarTramos(t.deudaPendienteTotal(),t.cantidadGuiasPendientes(),t.tramos());
        return t;
    }
    private static void validarCliente(ClienteDeudor c,LocalDate fecha) {
        dinero(c.creditoDisponible()); validarTramos(c.deudaPendienteTotal(),c.cantidadGuiasPendientes(),c.tramos());
        if(c.cantidadGuiasPendientes()>0) {
            if(c.fechaEntregaPendienteMasAntigua()==null || c.diasAntiguedadMaxima()==null || c.diasAntiguedadMaxima()<0
                    || ChronoUnit.DAYS.between(c.fechaEntregaPendienteMasAntigua(),fecha)!=c.diasAntiguedadMaxima()) throw inconsistencia();
        } else if(c.fechaEntregaPendienteMasAntigua()!=null || c.diasAntiguedadMaxima()!=null) throw inconsistencia();
        var u=c.ultimoPagoReal();
        if(u!=null && (u.fechaPago()==null || u.cantidadPagosEnFecha()<=0 || u.cantidadRevertidosEnFecha()<0
                || u.cantidadRevertidosEnFecha()>u.cantidadPagosEnFecha())) throw inconsistencia();
    }
    private static void validarTramos(BigDecimal deuda,long cantidad,List<ImporteTramo> tramos) {
        dinero(deuda);
        if(cantidad<0 || tramos==null || tramos.size()!=4) throw inconsistencia();
        BigDecimal suma=new BigDecimal("0.00"); long cuenta=0;
        for(int i=0;i<4;i++) {
            var t=tramos.get(i);
            if(t.tramo()!=Tramo.values()[i] || t.cantidadGuiasPendientes()<0) throw inconsistencia();
            suma=suma.add(dinero(t.importePendiente())); cuenta=Math.addExact(cuenta,t.cantidadGuiasPendientes());
        }
        if(suma.compareTo(deuda)!=0 || cuenta!=cantidad) throw inconsistencia();
    }
    private static BigDecimal dinero(BigDecimal n) {
        if(n==null || n.signum()<0) throw inconsistencia();
        try { return n.setScale(2,RoundingMode.UNNECESSARY); } catch(ArithmeticException e) { throw inconsistencia(); }
    }
    private static <T> Pagina<T> pagina(List<T> contenido,int page,int size,long cantidad) {
        return new Pagina<>(contenido,page,size,cantidad,cantidad/size+(cantidad%size==0?0:1),((long)page+1)*size<cantidad);
    }
    private static void validar(Integer cliente,int page,int size) {
        if((cliente!=null && cliente<=0) || page<0 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    private <T> T snapshot(Supplier<T> lectura) {
        if(TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("El reporte requiere su transaccion SNAPSHOT completa");
        TransactionStatus estado=null;
        try {
            estado=transacciones.getTransaction(SNAPSHOT); T respuesta=lectura.get(); transacciones.commit(estado); return respuesta;
        } catch(RuntimeException e) {
            if(estado!=null && !estado.isCompleted()) transacciones.rollback(estado);
            for(Throwable causa=e;causa!=null;causa=causa.getCause()) {
                if(causa instanceof org.springframework.dao.TransientDataAccessException || causa instanceof CannotCreateTransactionException
                        || (causa instanceof java.sql.SQLException s && (s.getErrorCode()==3951 || s.getErrorCode()==3952 || s.getErrorCode()==1205)))
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Reporte temporalmente no disponible");
            }
            if(e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
    }
    private static ResponseStatusException inconsistencia() { return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR); }
}
