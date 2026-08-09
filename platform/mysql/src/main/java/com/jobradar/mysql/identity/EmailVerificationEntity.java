package com.jobradar.mysql.identity;

import com.jobradar.identity.EmailVerification;
import com.jobradar.identity.EmailVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "email_verifications")
class EmailVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EmailVerificationStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected EmailVerificationEntity() {}

    private EmailVerificationEntity(EmailVerification verification) {
        this.id = verification.id();
        this.userId = verification.userId();
        this.tokenHash = verification.tokenHash();
        this.status = verification.status();
        this.expiresAt = verification.expiresAt();
        this.usedAt = verification.usedAt();
        this.createdAt = verification.createdAt();
        this.version = verification.version();
    }

    static EmailVerificationEntity from(EmailVerification verification) {
        return new EmailVerificationEntity(verification);
    }

    EmailVerification toDomain() {
        return new EmailVerification(
                id, userId, tokenHash, status, expiresAt, usedAt, createdAt, version);
    }
}
