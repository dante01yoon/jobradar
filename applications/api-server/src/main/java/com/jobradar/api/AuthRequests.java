package com.jobradar.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

final class AuthRequests {

    private AuthRequests() {}

    record Signup(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 72) String password) {}

    record Verify(@NotBlank String token) {}

    record Resend(@NotBlank @Email @Size(max = 320) String email) {}

    record Login(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank String password) {}
}
