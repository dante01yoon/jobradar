package com.jobradar.identity;

import com.jobradar.outbox.EventEnvelope;
import com.jobradar.outbox.OutboxRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "jobradar.identity.enabled", havingValue = "true")
public class IdentityService {

    private final UserAccountRepository users;
    private final EmailVerificationRepository verifications;
    private final RefreshTokenRepository refreshTokens;
    private final OutboxRepository outbox;
    private final PasswordEncoder passwordEncoder;
    private final SecureTokenGenerator tokenGenerator;
    private final TokenHasher tokenHasher;
    private final SecretCipher secretCipher;
    private final AccessTokenService accessTokens;
    private final Clock clock;
    private final Duration verificationLifetime;
    private final Duration verificationRateWindow;
    private final int verificationRateLimit;
    private final Duration refreshTokenLifetime;

    public IdentityService(
            UserAccountRepository users,
            EmailVerificationRepository verifications,
            RefreshTokenRepository refreshTokens,
            OutboxRepository outbox,
            PasswordEncoder passwordEncoder,
            SecureTokenGenerator tokenGenerator,
            TokenHasher tokenHasher,
            SecretCipher secretCipher,
            AccessTokenService accessTokens,
            Clock clock,
            @Value("${jobradar.identity.verification-lifetime:PT30M}")
                    Duration verificationLifetime,
            @Value("${jobradar.identity.verification-rate-window:PT15M}")
                    Duration verificationRateWindow,
            @Value("${jobradar.identity.verification-rate-limit:3}") int verificationRateLimit,
            @Value("${jobradar.identity.refresh-token-lifetime:P30D}")
                    Duration refreshTokenLifetime) {
        this.users = users;
        this.verifications = verifications;
        this.refreshTokens = refreshTokens;
        this.outbox = outbox;
        this.passwordEncoder = passwordEncoder;
        this.tokenGenerator = tokenGenerator;
        this.tokenHasher = tokenHasher;
        this.secretCipher = secretCipher;
        this.accessTokens = accessTokens;
        this.clock = clock;
        this.verificationLifetime = requirePositive(verificationLifetime, "verification lifetime");
        this.verificationRateWindow = requirePositive(verificationRateWindow, "verification rate window");
        if (verificationRateLimit < 1) {
            throw new IllegalArgumentException("Verification rate limit must be positive");
        }
        this.verificationRateLimit = verificationRateLimit;
        this.refreshTokenLifetime = requirePositive(refreshTokenLifetime, "refresh token lifetime");
    }

    @Transactional
    public SignupResult signup(String email, String rawPassword) {
        Instant now = clock.instant();
        String normalizedEmail = UserAccount.normalizeEmail(email);
        validatePassword(rawPassword);
        if (users.findByNormalizedEmail(normalizedEmail).isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }
        UserAccount user = users.save(UserAccount.signup(
                normalizedEmail, passwordEncoder.encode(rawPassword), UserRole.USER, now));
        dispatchVerification(user, now);
        return new SignupResult(user.id(), user.status());
    }

    @Transactional
    public boolean bootstrapAdmin(String email, String rawPassword) {
        Instant now = clock.instant();
        String normalizedEmail = UserAccount.normalizeEmail(email);
        validatePassword(rawPassword);
        var existing = users.findByNormalizedEmail(normalizedEmail);
        if (existing.isPresent()) {
            UserAccount user = existing.orElseThrow();
            if (user.role() == UserRole.ADMIN && user.canLogin()) {
                return false;
            }
            throw new IllegalStateException(
                    "Bootstrap admin email already belongs to a non-active-admin account");
        }
        UserAccount admin = UserAccount.signup(
                        normalizedEmail,
                        passwordEncoder.encode(rawPassword),
                        UserRole.ADMIN,
                        now)
                .verifyEmail(now);
        users.save(admin);
        return true;
    }

    @Transactional(noRollbackFor = InvalidVerificationTokenException.class)
    public VerificationResult verifyEmail(String rawToken) {
        Instant now = clock.instant();
        EmailVerification verification = verifications
                .lockByTokenHash(tokenHasher.hash(rawToken))
                .orElseThrow(InvalidVerificationTokenException::new);
        if (verification.status() != EmailVerificationStatus.PENDING
                || !verification.expiresAt().isAfter(now)) {
            if (verification.status() == EmailVerificationStatus.PENDING) {
                verifications.save(verification.expire(now));
            }
            throw new InvalidVerificationTokenException();
        }
        UserAccount user = users.lockById(verification.userId()).orElseThrow();
        verifications.save(verification.verify(now));
        UserAccount activeUser = users.save(user.verifyEmail(now));
        return new VerificationResult(activeUser.id(), activeUser.status());
    }

    @Transactional
    public void resendVerification(String email) {
        Instant now = clock.instant();
        String normalizedEmail = UserAccount.normalizeEmail(email);
        users.findByNormalizedEmail(normalizedEmail).ifPresent(user -> {
            if (user.status() != UserStatus.PENDING_VERIFICATION) {
                return;
            }
            if (verifications.countCreatedSince(user.id(), now.minus(verificationRateWindow))
                    >= verificationRateLimit) {
                throw new VerificationRateLimitedException();
            }
            verifications.findPendingByUserId(user.id()).stream()
                    .map(pending -> pending.expire(now))
                    .forEach(verifications::save);
            dispatchVerification(user, now);
        });
    }

    @Transactional
    public AuthenticationTokens login(String email, String rawPassword) {
        String normalizedEmail = UserAccount.normalizeEmail(email);
        UserAccount user = users.findByNormalizedEmail(normalizedEmail)
                .filter(UserAccount::canLogin)
                .filter(candidate -> passwordEncoder.matches(rawPassword, candidate.passwordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return createTokenFamily(user, clock.instant());
    }

    @Transactional(
            noRollbackFor = {
                InvalidRefreshTokenException.class,
                RefreshTokenReuseDetectedException.class
            })
    public AuthenticationTokens refresh(String rawToken) {
        Instant now = clock.instant();
        RefreshTokenSession current = refreshTokens
                .lockByTokenHash(tokenHasher.hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        if (current.status() == RefreshTokenStatus.ROTATED) {
            revokeReusedFamily(current, now);
            throw new RefreshTokenReuseDetectedException();
        }
        if (!current.isUsableAt(now)) {
            if (current.status() == RefreshTokenStatus.ACTIVE) {
                refreshTokens.save(current.revoke(now));
            }
            throw new InvalidRefreshTokenException();
        }
        UserAccount user = users.findById(current.userId())
                .filter(UserAccount::canLogin)
                .orElseThrow(InvalidRefreshTokenException::new);
        SecretValue replacementValue = tokenGenerator.generate();
        RefreshTokenSession replacement = refreshTokens.save(RefreshTokenSession.active(
                user.id(),
                current.familyId(),
                tokenHasher.hash(replacementValue),
                now,
                now.plus(refreshTokenLifetime)));
        refreshTokens.save(current.rotateTo(replacement.id(), now));
        IssuedAccessToken access = accessTokens.issue(user);
        return new AuthenticationTokens(
                access.token(),
                access.expiresAt(),
                replacementValue,
                replacement.expiresAt(),
                replacement.familyId());
    }

    @Transactional
    public void logout(String rawToken) {
        RefreshTokenSession current = refreshTokens
                .lockByTokenHash(tokenHasher.hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        Instant now = clock.instant();
        refreshTokens.lockByFamilyId(current.familyId()).stream()
                .filter(token -> token.status() != RefreshTokenStatus.REUSE_DETECTED)
                .map(token -> token.revoke(now))
                .forEach(refreshTokens::save);
    }

    private void dispatchVerification(UserAccount user, Instant now) {
        SecretValue rawToken = tokenGenerator.generate();
        EmailVerification verification = verifications.save(EmailVerification.pending(
                user.id(),
                tokenHasher.hash(rawToken),
                now,
                now.plus(verificationLifetime)));
        EventEnvelope event = new EventEnvelope(
                UUID.randomUUID(),
                "email.verification.requested.v1",
                1,
                now,
                UUID.randomUUID(),
                "email_verification",
                verification.id(),
                1,
                Map.of(
                        "userId", user.id(),
                        "verificationId", verification.id(),
                        "encryptedToken", secretCipher.encrypt(rawToken)));
        outbox.append(event, now);
    }

    private AuthenticationTokens createTokenFamily(UserAccount user, Instant now) {
        UUID familyId = UUID.randomUUID();
        SecretValue rawRefreshToken = tokenGenerator.generate();
        RefreshTokenSession refreshToken = refreshTokens.save(RefreshTokenSession.active(
                user.id(),
                familyId,
                tokenHasher.hash(rawRefreshToken),
                now,
                now.plus(refreshTokenLifetime)));
        IssuedAccessToken access = accessTokens.issue(user);
        return new AuthenticationTokens(
                access.token(),
                access.expiresAt(),
                rawRefreshToken,
                refreshToken.expiresAt(),
                familyId);
    }

    private void revokeReusedFamily(RefreshTokenSession reused, Instant now) {
        for (RefreshTokenSession token : refreshTokens.lockByFamilyId(reused.familyId())) {
            if (token.id().equals(reused.id())) {
                refreshTokens.save(token.detectReuse(now));
            } else if (token.status() != RefreshTokenStatus.REUSE_DETECTED) {
                refreshTokens.save(token.revoke(now));
            }
        }
    }

    private static void validatePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 12) {
            throw new IllegalArgumentException("Password must contain at least 12 characters");
        }
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }
    }

    private static Duration requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }
}
