package com.jobradar.mysql.identity;

import com.jobradar.identity.EmailVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EmailVerificationJpaRepository extends JpaRepository<EmailVerificationEntity, Long> {

    @Query(
            value = "SELECT * FROM email_verifications WHERE token_hash = :tokenHash FOR UPDATE",
            nativeQuery = true)
    Optional<EmailVerificationEntity> lockByTokenHash(@Param("tokenHash") String tokenHash);

    List<EmailVerificationEntity> findByUserIdAndStatusOrderByCreatedAtDesc(
            long userId, EmailVerificationStatus status);

    long countByUserIdAndCreatedAtGreaterThanEqual(long userId, Instant since);
}
