package com.jobradar.identity;

public final class EmailAlreadyRegisteredException extends RuntimeException {
    public EmailAlreadyRegisteredException() {
        super("Email address is already registered");
    }
}
