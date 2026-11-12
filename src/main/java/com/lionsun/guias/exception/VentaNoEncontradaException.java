package com.lionsun.guias.exception;

import com.lionsun.compartido.exception.ExcepcionNegocio;

public class VentaNoEncontradaException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    public VentaNoEncontradaException(String message) {
        super(message);
    }
}