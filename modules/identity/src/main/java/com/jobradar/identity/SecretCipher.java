package com.jobradar.identity;

public interface SecretCipher {

    String encrypt(SecretValue value);

    SecretValue decrypt(String encryptedValue);
}
