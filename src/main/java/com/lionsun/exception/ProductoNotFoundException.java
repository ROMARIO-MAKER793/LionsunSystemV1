package com.lionsun.exception;


public class ProductoNotFoundException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public ProductoNotFoundException(String message) {
        super(message);
    }
}