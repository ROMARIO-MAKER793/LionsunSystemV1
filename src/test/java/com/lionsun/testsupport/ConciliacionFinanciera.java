package com.lionsun.testsupport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Oráculo de pruebas sobre filas originales; no importa servicios ni entidades productivas. */
public final class ConciliacionFinanciera {
    private ConciliacionFinanciera() {}
    public static final BigDecimal CERO=new BigDecimal("0.00");
    public record Ajuste(int id,int guia,String tipo,BigDecimal monto) {}
    public record Pago(int id,BigDecimal monto,boolean revertido) {}
    public record Aplicacion(int id,int pago,int guia,int operacion,int secuencia,BigDecimal monto) {}
    public record Compensacion(int id,int aplicacion,BigDecimal monto) {}
    public record Guia(BigDecimal inicial,BigDecimal vigente,BigDecimal aplicado,BigDecimal saldo) {}
    public record Fuente(BigDecimal original,BigDecimal vigente,BigDecimal aplicado,BigDecimal disponible) {}
    public record Resultado(Map<Integer,Guia> guias,Map<Integer,Fuente> pagos,
        BigDecimal obligaciones,BigDecimal originales,BigDecimal revertidos,
        BigDecimal aplicado,BigDecimal deuda,BigDecimal credito) {}

    public static BigDecimal dinero(String n) {return exacto(new BigDecimal(n));}
    private static BigDecimal exacto(BigDecimal n) {return Objects.requireNonNull(n).setScale(2,RoundingMode.UNNECESSARY);}
    private static BigDecimal positivo(BigDecimal n) {n=exacto(n);exigir(n.signum()>0,"Importe no positivo");return n;}
    private static void exigir(boolean condicion,String mensaje) {if(!condicion)throw new AssertionError(mensaje);}
    private static void unico(Set<Integer> ids,int id) {exigir(ids.add(id),"Identidad repetida");}

    public static Resultado calcular(List<Ajuste> ajustes,List<Pago> pagos,
            List<Aplicacion> aplicaciones,List<Compensacion> compensaciones) {
        return calcular(ajustes,pagos,aplicaciones,compensaciones,Set.of());
    }
    public static Resultado calcular(List<Ajuste> ajustes,List<Pago> pagos,
            List<Aplicacion> aplicaciones,List<Compensacion> compensaciones,Set<Integer> anuladas) {
        var cierres=new HashSet<Integer>();
        var inicial=new HashMap<Integer,BigDecimal>();var vigentes=new HashMap<Integer,BigDecimal>();
        var ids=new HashSet<Integer>();
        for(var a:ajustes) {
            unico(ids,a.id());var monto=positivo(a.monto());
            switch(a.tipo()) {
                case "INICIAL" -> {exigir(inicial.putIfAbsent(a.guia(),monto)==null,"Dos iniciales");vigentes.merge(a.guia(),monto,BigDecimal::add);}
                case "CORRECCION_CARGO" -> vigentes.merge(a.guia(),monto,BigDecimal::add);
                case "CORRECCION_ABONO" -> vigentes.merge(a.guia(),monto.negate(),BigDecimal::add);
                case "ANULACION" -> {exigir(cierres.add(a.guia()),"Anulación repetida");vigentes.merge(a.guia(),monto.negate(),BigDecimal::add);}
                default -> throw new AssertionError("Tipo de ajuste no contemplado");
            }
        }
        var originales=new HashMap<Integer,Pago>();
        for(var p:pagos) {positivo(p.monto());exigir(originales.putIfAbsent(p.id(),p)==null,"Pago repetido");}
        var apps=new HashMap<Integer,Aplicacion>();var secuencias=new HashSet<String>();
        for(var a:aplicaciones) {
            positivo(a.monto());exigir(apps.putIfAbsent(a.id(),a)==null,"Aplicación repetida");
            exigir(a.secuencia()>0 && secuencias.add(a.operacion()+":"+a.secuencia()),"Secuencia inválida");
            exigir(originales.containsKey(a.pago()) && inicial.containsKey(a.guia()),"Fuente o guía ajena/ausente");
        }
        var liberado=new HashMap<Integer,BigDecimal>();ids.clear();
        for(var c:compensaciones) {unico(ids,c.id());exigir(apps.containsKey(c.aplicacion()),"Compensación sin aplicación");liberado.merge(c.aplicacion(),positivo(c.monto()),BigDecimal::add);}
        var porPago=new HashMap<Integer,BigDecimal>();var porGuia=new HashMap<Integer,BigDecimal>();
        for(var a:aplicaciones) {
            var neto=exacto(a.monto()).subtract(liberado.getOrDefault(a.id(),CERO));
            exigir(neto.signum()>=0,"Sobrecompensación");
            porPago.merge(a.pago(),neto,BigDecimal::add);porGuia.merge(a.guia(),neto,BigDecimal::add);
        }
        var fuentes=new HashMap<Integer,Fuente>();BigDecimal bruto=CERO,revertido=CERO,aplicado=CERO,credito=CERO;
        for(var p:pagos) {
            var original=exacto(p.monto());var vigente=p.revertido()?CERO:original;
            var neto=porPago.getOrDefault(p.id(),CERO);var disponible=vigente.subtract(neto);
            exigir(disponible.signum()>=0,"Pago sobreaplicado o reversión incompleta");
            if(p.revertido())exigir(neto.signum()==0 && disponible.signum()==0,"Revertido con neto/disponible");
            fuentes.put(p.id(),new Fuente(original,vigente,neto,disponible));
            bruto=bruto.add(original);if(p.revertido())revertido=revertido.add(original);
            aplicado=aplicado.add(neto);credito=credito.add(disponible);
        }
        var guias=new HashMap<Integer,Guia>();BigDecimal deuda=CERO,obligaciones=CERO,aplicadoGuias=CERO;
        for(var e:vigentes.entrySet()) {
            exigir(inicial.containsKey(e.getKey()),"Falta inicial");
            exigir(anuladas.contains(e.getKey())?e.getValue().signum()==0 && cierres.contains(e.getKey()):e.getValue().signum()>0 && !cierres.contains(e.getKey()),"Obligación/cierre inválidos");
            var neto=porGuia.getOrDefault(e.getKey(),CERO);var saldo=e.getValue().subtract(neto);
            exigir(!anuladas.contains(e.getKey()) || neto.signum()==0,"Anulada aplicada");
            exigir(saldo.signum()>=0,"Guía sobreaplicada");
            guias.put(e.getKey(),new Guia(inicial.get(e.getKey()),e.getValue(),neto,saldo));
            deuda=deuda.add(saldo);obligaciones=obligaciones.add(e.getValue());aplicadoGuias=aplicadoGuias.add(neto);
        }
        exigir(cierres.equals(anuladas),"Referencia de anulación sin cierre");
        exigir(aplicadoGuias.compareTo(aplicado)==0,"Aplicaciones por guía/pago no concilian");
        exigir(bruto.subtract(revertido).compareTo(aplicado.add(credito))==0,"Dinero no conservado");
        exigir(obligaciones.subtract(aplicado).compareTo(deuda)==0,"Obligaciones no conciliadas");
        return new Resultado(Map.copyOf(guias),Map.copyOf(fuentes),obligaciones,bruto,revertido,aplicado,deuda,credito);
    }
    public static void comprobar(Resultado r,String deuda,String credito) {
        exigir(r.deuda().equals(dinero(deuda)),"Deuda distinta del esperado: "+r.deuda());
        exigir(r.credito().equals(dinero(credito)),"Crédito distinto del esperado: "+r.credito());
    }
}
