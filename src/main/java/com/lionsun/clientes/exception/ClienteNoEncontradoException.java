package com.lionsun.clientes.exception;

import com.lionsun.compartido.exception.ExcepcionNegocio;

public class ClienteNoEncontradoException extends ExcepcionNegocio {

	private static final long serialVersionUID = 1L;

	public ClienteNoEncontradoException(String message) {
		super(message);
	}
}
