package com.jobradar.api;

import com.jobradar.identity.AuthenticationTokens;
import com.jobradar.identity.SignupResult;
import com.jobradar.identity.VerificationResult;
import java.time.Instant;

final class AuthResponses {

    private AuthResponses() {}

    record Signup(long userId, String status) {
        static Signup from(SignupResult result) {
            return new Signup(result.userId(), result.status().name());
        }
    }

    record Verification(long userId, String status) {
        static Verification from(VerificationResult result) {
            return new Verification(result.userId(), result.status().name());
        }
    }

    record Token(String accessToken, String tokenType, Instant expiresAt) {
        static Token from(AuthenticationTokens tokens) {
            return new Token(tokens.accessToken().value(), "Bearer", tokens.accessTokenExpiresAt());
        }
    }
}
