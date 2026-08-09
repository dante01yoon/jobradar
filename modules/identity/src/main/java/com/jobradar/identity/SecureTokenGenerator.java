package com.jobradar.identity;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

@Component
public class SecureTokenGenerator {

    private final SecureRandom secureRandom = new SecureRandom();

    public SecretValue generate() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return new SecretValue(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }
}
