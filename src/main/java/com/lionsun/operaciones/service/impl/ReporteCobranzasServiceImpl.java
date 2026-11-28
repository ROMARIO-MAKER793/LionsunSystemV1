package com.lionsun.operaciones.service.impl;
import com.lionsun.cobranzas.entity.MetodoPago;
import com.lionsun.operaciones.dto.*;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.*;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository;
import com.lionsun.operaciones.repository.ReporteCobranzasRepository.*;
import com.lionsun.operaciones.service.ReporteCobranzasService;
import java.math.*;
import java.time.*;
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
public class ReporteCobranzasServiceImpl implements ReporteCobranzasService {
    private final ReporteCobranzasRepository reporte;
    private final PlatformTransactionManager transacciones;
    private final Clock clock;
    @Override
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ArchivoCsv exportar(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago, Integer cobradorId) {
        validar(desde,hasta,clienteId,cobradorId,0,20);
        if(java.time.temporal.ChronoUnit.DAYS.between(desde,hasta)>=31)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Máximo 31 días inclusivos");
        var eventos=snapshot(()->{
            var t=totales(reporte.totales(desde,hasta,clienteId,metodoPago,cobradorId));
            long cantidad=Math.addExact(t.cantidadIngresos(),t.cantidadReversiones());
            if(cantidad>1000) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"La exportación supera 1000 movimientos; reduce los filtros");
            var filas=reporte.eventos(desde,hasta,clienteId,metodoPago,cobradorId,0,1001);
            if(filas.size()!=cantidad) throw inconsistencia();
            return filas.stream().map(this::evento).toList();
        });
        // La lectura ya terminó: no depende de la velocidad de descarga del cliente.
        return new ArchivoCsv(CsvCobranzas.generar(eventos),eventos.size());
    }
    private static final TransactionDefinition SNAPSHOT = new TransactionDefinition() {
        @Override public int getIsolationLevel() { return 4096; }
        @Override public boolean isReadOnly() { return true; }
        @Override public String getName() { return "reporte-cobranzas-snapshot"; }
    };
    @Override public ReporteCobranzasResponse obtener(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago,
            Integer cobradorId, int page, int size) {
        validar(desde,hasta,clienteId,cobradorId,page,size);
        return snapshot(() -> {
            var t=totales(reporte.totales(desde,hasta,clienteId,metodoPago,cobradorId));
            var filas=reporte.eventos(desde,hasta,clienteId,metodoPago,cobradorId,(long)page*size,size);
            return new ReporteCobranzasResponse(new Periodo(desde,hasta),new Filtros(clienteId,metodoPago,cobradorId),t,
                    pagina(filas.stream().map(this::evento).toList(),page,size,Math.addExact(t.cantidadIngresos(),t.cantidadReversiones())),clock.instant(),"America/Lima");
        });
    }
    @Override public ReporteCobranzasAgrupacionesResponse agrupar(LocalDate desde, LocalDate hasta, Integer clienteId, MetodoPago metodoPago,
            Integer cobradorId, Agrupacion agruparPor, int page, int size) {
        validar(desde,hasta,clienteId,cobradorId,page,size);
        if(agruparPor==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return snapshot(() -> {
            var t=totales(reporte.totales(desde,hasta,clienteId,metodoPago,cobradorId));
            long cantidad=reporte.contarGrupos(desde,hasta,clienteId,metodoPago,cobradorId,agruparPor);
            var filas=reporte.grupos(desde,hasta,clienteId,metodoPago,cobradorId,agruparPor,(long)page*size,size);
            var grupos=filas.stream().map(f->new Grupo(f.metodo()==null?null:MetodoPago.valueOf(f.metodo()),
                    f.cobradorId()==null?null:new Persona(f.cobradorId(),f.nombre()),totales(f.resumen()))).toList();
            return new ReporteCobranzasAgrupacionesResponse(new Periodo(desde,hasta),new Filtros(clienteId,metodoPago,cobradorId),t,
                    agruparPor,pagina(grupos,page,size,cantidad),clock.instant(),"America/Lima");
        });
    }
    private Evento evento(Fila f) {
        var monto=dinero(f.monto());
        if(monto.signum()==0) throw inconsistencia();
        return new Evento(f.tipo(),f.referenciaId(),f.pagoId(),f.codigoPago(),f.cobranzaId(),f.fecha(),f.fechaPago(),f.metodo(),
                f.cliente(),f.cobrador(),f.actor(),f.operacionId(),f.registradoEn(),monto,
                f.tipo()==Tipo.INGRESO_PAGO?monto:monto.negate(),f.revertido()?"REVERTIDO":"VIGENTE",f.referencia());
    }
    private static Totales totales(Resumen r) {
        if(r==null || r.invalido()!=0 || r.ingresos()<0 || r.reversos()<0) throw inconsistencia();
        var bruto=dinero(r.bruto()); var reversiones=dinero(r.reversiones());
        return new Totales(bruto,reversiones,bruto.subtract(reversiones),r.ingresos(),r.reversos());
    }
    private static BigDecimal dinero(BigDecimal monto) {
        if(monto==null || monto.signum()<0) throw inconsistencia();
        try { return monto.setScale(2,RoundingMode.UNNECESSARY); }
        catch(ArithmeticException e) { throw inconsistencia(); }
    }
    private static <T> Pagina<T> pagina(List<T> filas,int page,int size,long cantidad) {
        if(cantidad<0) throw inconsistencia();
        return new Pagina<>(filas,page,size,cantidad,cantidad/size+(cantidad%size==0?0:1),((long)page+1)*size<cantidad);
    }
    private static void validar(LocalDate desde,LocalDate hasta,Integer cliente,Integer cobrador,int page,int size) {
        if(desde==null || hasta==null || desde.isAfter(hasta) || (cliente!=null && cliente<=0)
                || (cobrador!=null && cobrador<=0) || page<0 || size<1 || size>100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    private <T> T snapshot(Supplier<T> lectura) {
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("El reporte debe establecer su transaccion SNAPSHOT completa");
        TransactionStatus estado=null;
        try {
            estado=transacciones.getTransaction(SNAPSHOT);
            T respuesta=lectura.get(); transacciones.commit(estado); return respuesta;
        } catch(RuntimeException e) {
            if(estado!=null && !estado.isCompleted()) transacciones.rollback(estado);
            if(noDisponible(e)) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Reporte temporalmente no disponible");
            if(e instanceof org.springframework.dao.DataAccessException) throw inconsistencia();
            throw e;
        }
    }
    private static boolean noDisponible(Throwable fallo) {
        for(Throwable e=fallo;e!=null;e=e.getCause()) {
            if(e instanceof org.springframework.dao.TransientDataAccessException || e instanceof CannotCreateTransactionException) return true;
            if(e instanceof java.sql.SQLException s && (s.getErrorCode()==3951 || s.getErrorCode()==3952 || s.getErrorCode()==1205)) return true;
        }
        return false;
    }
    private static ResponseStatusException inconsistencia() { return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR); }
}
