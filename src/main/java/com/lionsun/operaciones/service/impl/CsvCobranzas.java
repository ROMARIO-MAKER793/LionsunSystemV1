package com.lionsun.operaciones.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.List;
import com.lionsun.operaciones.dto.ReporteCobranzasResponse.Evento;

/** CSV para importación Excel: punto decimal, punto y coma, texto protegido. */
public final class CsvCobranzas {
    private CsvCobranzas() {}
    public static final String CABECERA="Fecha efectiva;Tipo;Cliente ID;Cliente;Método;Cobrador ID;Cobrador;Pago ID;Código pago;Cobranza ID;Importe original PEN;Efecto PEN;Estado actual;Fecha pago original;Operación ID;Actor ID;Actor;Registro UTC;Referencia";
    public static byte[] generar(List<Evento> eventos) {
        var csv=new StringBuilder("\uFEFF").append(CABECERA).append("\r\n");
        for(var e:eventos) {
            csv.append(String.join(";",e.fechaEfectiva().toString(),e.tipo().name(),e.cliente().id().toString(),texto(e.cliente().nombre()),e.metodoPago().name(),e.cobrador().id().toString(),texto(e.cobrador().nombre()),e.pagoId().toString(),texto(e.codigoPago()),e.cobranzaId().toString(),e.montoOriginal().toPlainString(),e.importeNeto().toPlainString(),e.estadoPagoActual(),e.fechaPagoOriginal().toString(),e.operacionId().toString(),e.actor().id().toString(),texto(e.actor().nombre()),e.registradoEn().toString(),texto(e.referenciaExterna()))).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static String texto(String valor) {
        if(valor==null) valor="";
        // Todo texto no confiable se fuerza a literal. No usar fórmulas ="...".
        return "\"'"+valor.replace("\"","\"\"")+"\"";
    }
}
