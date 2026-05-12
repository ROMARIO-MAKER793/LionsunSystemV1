package com.lionsun.exception;

public class PagoNotFoundException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public PagoNotFoundException(String message) {
        super(message);
    }
}