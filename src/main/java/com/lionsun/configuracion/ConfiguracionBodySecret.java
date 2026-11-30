package com.lionsun.configuracion;

import com.lionsun.operaciones.exception.BodySecretNoDisponible;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;

/** Pertenencia externa por entorno; nunca interpreta nombres como identidad. */
public final class ConfiguracionBodySecret {
    public static final String CODIGO = "BODY_SECRET";
    public static final String NOMBRE = "Body Secret";
    private final String habilitado;
    private final String miembros;

    public ConfiguracionBodySecret(
            @Value("${lionsun.body-secret.habilitado:false}") String habilitado,
            @Value("${lionsun.body-secret.miembros:}") String miembros) {
        this.habilitado = habilitado;
        this.miembros = miembros;
    }

    public record Miembro(Integer clienteId, String documento) {
        @Override public String toString() { return "Miembro[identidad protegida]"; }
    }

    public List<Miembro> miembrosValidados() {
        if ("false".equalsIgnoreCase(habilitado)) throw BodySecretNoDisponible.deshabilitado();
        if (!"true".equalsIgnoreCase(habilitado) || miembros == null) throw BodySecretNoDisponible.configuracion();
        var entradas = miembros.split(",", -1);
        if (entradas.length != 4) throw BodySecretNoDisponible.configuracion();
        var resultado = new ArrayList<Miembro>();
        var ids = new HashSet<Integer>();
        var documentos = new HashSet<String>();
        for (String entrada : entradas) {
            var partes = entrada.trim().split(":", -1);
            if (partes.length != 2 || !partes[0].matches("[1-9][0-9]{0,9}")
                    || !partes[1].matches("[0-9]{11}")) throw BodySecretNoDisponible.configuracion();
            int id;
            try { id = Integer.parseInt(partes[0]); }
            catch (NumberFormatException e) { throw BodySecretNoDisponible.configuracion(); }
            if (!ids.add(id) || !documentos.add(partes[1])) throw BodySecretNoDisponible.configuracion();
            resultado.add(new Miembro(id, partes[1]));
        }
        return List.copyOf(resultado);
    }
}
