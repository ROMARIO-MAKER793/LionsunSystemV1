package com.lionsun.exception;

public class UsuarioNotFoundException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public UsuarioNotFoundException(String message) {
        super(message);
    }
}