package com.zigzag.sizz.auth.exception;

public class AccountNotVerifiedException extends RuntimeException{
    public AccountNotVerifiedException() {
        super("La cuenta aún no ha sido verificada.");
    }
}
