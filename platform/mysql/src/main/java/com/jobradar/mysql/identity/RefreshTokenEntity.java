package com.jobradar.mysql.identity;

import com.jobradar.identity.RefreshTokenSession;
import com.jobradar.identity.RefreshTokenStatus;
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
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
class RefreshTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "family_id", nullable = false, length = 36)
    private String familyId;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RefreshTokenStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "rotated_to_id")
    private Long rotatedToId;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected RefreshTokenEntity() {}

    private RefreshTokenEntity(RefreshTokenSession token) {
        this.id = token.id();
        this.userId = token.userId();
        this.familyId = token.familyId().toString();
        this.tokenHash = token.tokenHash();
        this.status = token.status();
        this.expiresAt = token.expiresAt();
        this.rotatedToId = token.rotatedToId();
        this.lastUsedAt = token.lastUsedAt();
        this.revokedAt = token.revokedAt();
        this.createdAt = token.createdAt();
        this.version = token.version();
    }

    static RefreshTokenEntity from(RefreshTokenSession token) {
        return new RefreshTokenEntity(token);
    }

    RefreshTokenSession toDomain() {
        return new RefreshTokenSession(
                id,
                userId,
                UUID.fromString(familyId),
                tokenHash,
                status,
                expiresAt,
                rotatedToId,
                lastUsedAt,
                revokedAt,
                createdAt,
                version);
    }
}
