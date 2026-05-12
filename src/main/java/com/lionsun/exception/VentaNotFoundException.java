package com.lionsun.exception;

public class VentaNotFoundException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public VentaNotFoundException(String message) {
        super(message);
    }
}