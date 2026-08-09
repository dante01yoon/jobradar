package com.jobradar.mysql.identity;

import com.jobradar.identity.UserAccount;
import com.jobradar.identity.UserRole;
import com.jobradar.identity.UserStatus;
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
@Table(name = "users")
class UserAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "normalized_email", nullable = false, length = 320, unique = true)
    private String normalizedEmail;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserStatus status;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "disabled_at")
    private Instant disabledAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected UserAccountEntity() {}

    private UserAccountEntity(UserAccount user) {
        this.id = user.id();
        this.email = user.email();
        this.normalizedEmail = user.normalizedEmail();
        this.passwordHash = user.passwordHash();
        this.role = user.role();
        this.status = user.status();
        this.emailVerifiedAt = user.emailVerifiedAt();
        this.disabledAt = user.disabledAt();
        this.createdAt = user.createdAt();
        this.updatedAt = user.updatedAt();
        this.version = user.version();
    }

    static UserAccountEntity from(UserAccount user) {
        return new UserAccountEntity(user);
    }

    UserAccount toDomain() {
        return new UserAccount(
                id,
                email,
                normalizedEmail,
                passwordHash,
                role,
                status,
                emailVerifiedAt,
                disabledAt,
                createdAt,
                updatedAt,
                version);
    }
}
