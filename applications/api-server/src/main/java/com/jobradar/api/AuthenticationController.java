package com.jobradar.api;

import com.jobradar.identity.AuthenticationTokens;
import com.jobradar.identity.IdentityService;
import com.jobradar.identity.InvalidRefreshTokenException;
import com.jobradar.identity.SecretValue;
import com.jobradar.identity.SecureTokenGenerator;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthenticationController {

    static final String REFRESH_COOKIE = "jobradar_refresh";
    static final String CSRF_COOKIE = "jobradar_csrf";
    static final String COOKIE_PATH = "/api/v1/auth";

    private final IdentityService identityService;
    private final SecureTokenGenerator tokenGenerator;
    private final Clock clock;

    public AuthenticationController(
            IdentityService identityService, SecureTokenGenerator tokenGenerator, Clock clock) {
        this.identityService = identityService;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponses.Signup signup(@Valid @RequestBody AuthRequests.Signup request) {
        return AuthResponses.Signup.from(identityService.signup(request.email(), request.password()));
    }

    @PostMapping("/email-verifications")
    public AuthResponses.Verification verify(@Valid @RequestBody AuthRequests.Verify request) {
        return AuthResponses.Verification.from(identityService.verifyEmail(request.token()));
    }

    @PostMapping("/email-verifications/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resend(@Valid @RequestBody AuthRequests.Resend request) {
        identityService.resendVerification(request.email());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponses.Token> login(
            @Valid @RequestBody AuthRequests.Login request) {
        return tokenResponse(identityService.login(request.email(), request.password()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponses.Token> refresh(HttpServletRequest request) {
        return tokenResponse(identityService.refresh(requiredRefreshToken(request)));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        identityService.logout(requiredRefreshToken(request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expiredCookie(REFRESH_COOKIE, true).toString())
                .header(HttpHeaders.SET_COOKIE, expiredCookie(CSRF_COOKIE, false).toString())
                .build();
    }

    private ResponseEntity<AuthResponses.Token> tokenResponse(AuthenticationTokens tokens) {
        SecretValue csrf = tokenGenerator.generate();
        Duration refreshMaxAge = Duration.between(clock.instant(), tokens.refreshTokenExpiresAt());
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookie(REFRESH_COOKIE, tokens.refreshToken().value(), true, refreshMaxAge)
                                .toString())
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookie(CSRF_COOKIE, csrf.value(), false, refreshMaxAge).toString())
                .body(AuthResponses.Token.from(tokens));
    }

    private static String requiredRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            return Arrays.stream(cookies)
                    .filter(cookie -> REFRESH_COOKIE.equals(cookie.getName()))
                    .map(Cookie::getValue)
                    .findFirst()
                    .orElseThrow(InvalidRefreshTokenException::new);
        }
        throw new InvalidRefreshTokenException();
    }

    private static ResponseCookie cookie(
            String name, String value, boolean httpOnly, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(httpOnly)
                .secure(true)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge)
                .build();
    }

    private static ResponseCookie expiredCookie(String name, boolean httpOnly) {
        return cookie(name, "", httpOnly, Duration.ZERO);
    }
}
