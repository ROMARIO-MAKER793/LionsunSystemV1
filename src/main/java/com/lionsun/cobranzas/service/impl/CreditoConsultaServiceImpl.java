package com.lionsun.cobranzas.service.impl;

import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.cobranzas.dto.CreditoResponse;
import com.lionsun.cobranzas.dto.MovimientosCreditoResponse;
import com.lionsun.cobranzas.repository.PagoRepository;
import com.lionsun.cobranzas.service.CreditoConsultaService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Transactional(readOnly=true)
@PreAuthorize("hasAnyRole('VENDEDOR','ADMINISTRADOR','LECTOR')")
public class CreditoConsultaServiceImpl implements CreditoConsultaService {
    private final ClienteRepository clientes;
    private final PagoRepository pagos;
    private static final BigDecimal CERO = new BigDecimal("0.00");

    @Override
    public CreditoResponse obtener(Integer clienteId, int page, int size) {
        validarPagina(page, size);
        var resumen = disponibilidad(clienteId);
        long offset = (long) page * size;
        int inicio = (int) Math.min(offset, resumen.fuentes().size());
        int fin = (int) Math.min(offset + size, resumen.fuentes().size());
        return new CreditoResponse(clienteId, resumen.total(),
                List.copyOf(resumen.fuentes().subList(inicio, fin)), page, size, fin < resumen.fuentes().size());
    }

    @Override
    public BigDecimal total(Integer clienteId) {
        return disponibilidad(clienteId).total();
    }

    @Override
    public MovimientosCreditoResponse movimientos(Integer clienteId, int page, int size) {
        validarPagina(page, size);
        disponibilidad(clienteId); // Validar todos los pagos, incluso con página vacía.
        var filas = pagos.movimientosCredito(clienteId, (long) page * size, size + 1);
        var contenido = filas.stream().limit(size).map(f -> new MovimientosCreditoResponse.Movimiento(
                f.getTipo(), f.getReferenciaId(), f.getPagoId(), f.getCodigoPago(), f.getCobranzaId(),
                f.getGuiaId(), f.getAplicacionId(), f.getOperacionId(), f.getTipoOperacion(), f.getActorId(),
                // datetime2 conserva componentes UTC sin offset; evitar la zona JVM al extraerlas.
                f.getFechaEfectiva(), LocalDateTime.parse(f.getRegistradoEnUtc()).toInstant(ZoneOffset.UTC), centavos(f.getImporte()))).toList();
        return new MovimientosCreditoResponse(clienteId, contenido, page, size, filas.size() > size);
    }

    @Override
    public Disponibilidad disponibilidad(Integer clienteId) {
        clientes.bloquearCuentaLectura(clienteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        BigDecimal total = CERO;
        var fuentes = new ArrayList<CreditoResponse.PagoFuente>();
        for (var p : pagos.creditoPorCliente(clienteId)) {
            if (!Integer.valueOf(0).equals(p.getInvalido()) || p.getRevertido() == null
                    || (p.getRevertido() != 0 && p.getRevertido() != 1)) throw inconsistencia();
            var monto = centavos(p.getMonto());
            var aplicado = centavos(p.getAplicadoNeto());
            if (monto.signum() <= 0 || aplicado.signum() < 0 || aplicado.compareTo(monto) > 0
                    || (p.getRevertido() == 1 && aplicado.signum() != 0)) throw inconsistencia();
            var disponible = p.getRevertido() == 1 ? CERO : monto.subtract(aplicado);
            total = total.add(disponible);
            if (disponible.signum() > 0) fuentes.add(new CreditoResponse.PagoFuente(p.getPagoId(),
                    p.getCodigoPago(), p.getCobranzaId(), p.getOperacionId(), p.getFechaPago(), monto, aplicado, disponible));
        }
        return new Disponibilidad(total, List.copyOf(fuentes));
    }

    private static void validarPagina(int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    private static BigDecimal centavos(BigDecimal monto) {
        if (monto == null) throw inconsistencia();
        try { return monto.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw inconsistencia(); }
    }

    private static ResponseStatusException inconsistencia() {
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
