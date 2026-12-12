package com.zigzag.sizz.auth.exception;

public class EmailAlreadyExistsException extends RuntimeException {

	public EmailAlreadyExistsException() {
		super("El correo ya esta registrado");
	}
}
