package com.jobradar.identity;

public final class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Email or password is invalid");
    }
}
