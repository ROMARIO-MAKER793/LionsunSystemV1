package com.lionsun.testsupport;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/** Invalida pruebas con etapas lentas, incluso si terminan antes de ser observadas. */
public final class GuardaEsperas implements AutoCloseable {
    public interface Etapa extends AutoCloseable { @Override void close(); }
    private static final long UMBRAL_MS = 10_000;
    private final LongSupplier reloj;
    private final AtomicReference<String> primera = new AtomicReference<>();
    private final AtomicBoolean cerrado = new AtomicBoolean();

    public GuardaEsperas() {this(System::nanoTime);}
    public GuardaEsperas(LongSupplier reloj) {this.reloj=Objects.requireNonNull(reloj);}

    public Etapa etapa(String nombre) {
        if(cerrado.get())throw new IllegalStateException("Guarda cerrada");
        long inicio=reloj.getAsLong();
        var terminada=new AtomicBoolean();
        return () -> {
            if(!terminada.compareAndSet(false,true))return;
            long ms=TimeUnit.NANOSECONDS.toMillis(reloj.getAsLong()-inicio);
            if(ms>=UMBRAL_MS)primera.compareAndSet(null,"nombre="+nombre+" duracionMs="+ms);
        };
    }
    public String primeraIncidencia() {return primera.get();}
    public void exigirSinEsperas() {
        if(primera.get()!=null)throw new AssertionError("Verificacion detenida: espera diagnosticada; revisar evidencias antes de otra etapa: "+primera.get());
    }
    public boolean recursosCerrados() {return cerrado.get();}
    // Sin hilos, ejecutores ni conexiones propios: close solo cierra el ciclo de uso.
    @Override public void close() {cerrado.set(true);}
}
