package com.lionsun.clientes.service.impl;
import com.lionsun.clientes.dto.EstadoCuentaResponse;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.EstadoCuentaService;
import com.lionsun.guias.repository.VentaRepository;
import com.lionsun.guias.repository.AjusteRepository;
import com.lionsun.cobranzas.repository.AplicacionPagoRepository;
import com.lionsun.cobranzas.repository.PagoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Transactional(readOnly=true)
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
public class EstadoCuentaServiceImpl implements EstadoCuentaService {
    private final ClienteRepository clientes;
    private final VentaRepository ventas;
    private final AjusteRepository ajustes;
    private final AplicacionPagoRepository aplicaciones;
    private final PagoRepository pagos;
    private final com.lionsun.cobranzas.service.CreditoConsultaService credito;
    private static final BigDecimal CERO = new BigDecimal("0.00");

    @Override
    public EstadoCuentaResponse obtener(Integer clienteId) {
        var cliente = clientes.bloquearCuentaLectura(clienteId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // Retener todas las guías antes de leer movimientos: correcciones comparten puerta S.
        var guias = ventas.bloquearParaEstadoCuenta(clienteId);
        var vigentes = new HashMap<Integer,BigDecimal>();
        for (var fila : ajustes.resumenCuenta(clienteId)) {
            if (!Long.valueOf(1).equals(fila.getIniciales())) throw inconsistencia();
            var monto = centavos(fila.getVigente());
            if (monto.signum() < 0 || vigentes.putIfAbsent(fila.getVentaId(),monto) != null)
                throw inconsistencia();
        }
        var aplicados = new HashMap<Integer,BigDecimal>();
        for (var fila : aplicaciones.totalesPorCliente(clienteId)) {
            var monto = centavos(fila.getMonto());
            if (monto.signum() < 0 || aplicados.putIfAbsent(fila.getVentaId(),monto) != null)
                throw inconsistencia();
        }
        BigDecimal vigenteTotal=CERO, aplicadoTotal=CERO, pendienteTotal=CERO;
        var cierres=new HashMap<Integer,AjusteRepository.Cierre>();
        for(int inicio=0;inicio<guias.size();inicio+=500) {
            var ids=guias.subList(inicio,Math.min(inicio+500,guias.size())).stream().map(g->g.getId()).toList();
            for(var c:ajustes.cierresPorGuias(ids))if(cierres.putIfAbsent(c.getGuiaId(),c)!=null)throw inconsistencia();
        }
        long pendientes=0;
        for (var guia : guias) {
            var vigente = vigentes.remove(guia.getId());
            if (vigente == null) throw inconsistencia();
            var aplicado = aplicados.remove(guia.getId());
            if (aplicado == null) aplicado=CERO;
            var saldo=vigente.subtract(aplicado);
            com.lionsun.guias.service.impl.ValidacionCierreGuia.validar(guia.getOperacionAnulacionId(),vigente,aplicado,cierres.get(guia.getId()));
            if (saldo.signum()<0) throw inconsistencia();
            if (saldo.signum()>0) pendientes++;
            vigenteTotal=vigenteTotal.add(vigente);
            aplicadoTotal=aplicadoTotal.add(aplicado);
            pendienteTotal=pendienteTotal.add(saldo);
        }
        if (!vigentes.isEmpty() || !aplicados.isEmpty()) throw inconsistencia();
        var ultimos=pagos.ultimoPorCliente(clienteId,org.springframework.data.domain.PageRequest.of(0,1));
        EstadoCuentaResponse.UltimoPago ultimo=null;
        if (!ultimos.isEmpty()) {
            var p=ultimos.getFirst();
            ultimo=new EstadoCuentaResponse.UltimoPago(p.getPagoId(),p.getCodigoPago(),p.getCobranzaId(),
                centavos(p.getMonto()),p.getMetodoPago(),p.getFechaPago(),p.getOperacionId(),p.getRegistradoEn());
        }
        return new EstadoCuentaResponse(new EstadoCuentaResponse.Cliente(cliente.getId(),cliente.getNombre()),
            pendienteTotal,pendientes,vigenteTotal,aplicadoTotal,ultimo,credito.total(clienteId));
    }
    private static BigDecimal centavos(BigDecimal monto) {
        if (monto==null) throw inconsistencia();
        try { return monto.setScale(2,RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw inconsistencia(); }
    }
    private static ResponseStatusException inconsistencia() {
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
