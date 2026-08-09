package com.jobradar.mysql.identity;

import com.jobradar.identity.EmailVerification;
import com.jobradar.identity.EmailVerificationRepository;
import com.jobradar.identity.EmailVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class EmailVerificationPersistenceAdapter implements EmailVerificationRepository {

    private final EmailVerificationJpaRepository repository;

    public EmailVerificationPersistenceAdapter(EmailVerificationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public EmailVerification save(EmailVerification verification) {
        return repository.saveAndFlush(EmailVerificationEntity.from(verification)).toDomain();
    }

    @Override
    public Optional<EmailVerification> lockByTokenHash(String tokenHash) {
        return repository.lockByTokenHash(tokenHash).map(EmailVerificationEntity::toDomain);
    }

    @Override
    public List<EmailVerification> findPendingByUserId(long userId) {
        return repository
                .findByUserIdAndStatusOrderByCreatedAtDesc(
                        userId, EmailVerificationStatus.PENDING)
                .stream()
                .map(EmailVerificationEntity::toDomain)
                .toList();
    }

    @Override
    public long countCreatedSince(long userId, Instant since) {
        return repository.countByUserIdAndCreatedAtGreaterThanEqual(userId, since);
    }
}
