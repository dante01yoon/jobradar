package com.jobradar.identity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailVerificationRepository {

    EmailVerification save(EmailVerification verification);

    Optional<EmailVerification> lockByTokenHash(String tokenHash);

    List<EmailVerification> findPendingByUserId(long userId);

    long countCreatedSince(long userId, Instant since);
}
