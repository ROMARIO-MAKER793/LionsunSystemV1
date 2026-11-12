package com.lionsun.cobranzas.exception;

import com.lionsun.compartido.exception.ExcepcionNegocio;

public class PagoNoEncontradoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    public PagoNoEncontradoException(String message) {
        super(message);
    }
}