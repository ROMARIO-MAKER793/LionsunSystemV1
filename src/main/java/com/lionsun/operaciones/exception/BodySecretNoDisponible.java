package com.lionsun.operaciones.exception;

/** Errores seguros: no incluyen IDs configurados ni documentos esperados. */
public final class BodySecretNoDisponible extends RuntimeException {
    private final String codigo;
    private BodySecretNoDisponible(String codigo, String mensaje) { super(mensaje); this.codigo = codigo; }
    public String codigo() { return codigo; }
    public static BodySecretNoDisponible deshabilitado() {
        return new BodySecretNoDisponible("BODY_SECRET_NO_HABILITADO", "La consulta de Body Secret no está habilitada.");
    }
    public static BodySecretNoDisponible configuracion() {
        return new BodySecretNoDisponible("BODY_SECRET_CONFIGURACION_INVALIDA",
                "No se pudo verificar la identidad de las cuatro empresas. Solicita al responsable revisar la configuración.");
    }
}
