package com.lionsun.exception;

public class ClienteNotFoundException extends BusinessException {
	
	private static final long serialVersionUID = 1L;
	
	public ClienteNotFoundException(String message) {
		super(message);
	}
}
