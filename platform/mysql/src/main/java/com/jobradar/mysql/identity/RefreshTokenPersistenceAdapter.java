package com.jobradar.mysql.identity;

import com.jobradar.identity.RefreshTokenRepository;
import com.jobradar.identity.RefreshTokenSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class RefreshTokenPersistenceAdapter implements RefreshTokenRepository {

    private final RefreshTokenJpaRepository repository;

    public RefreshTokenPersistenceAdapter(RefreshTokenJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public RefreshTokenSession save(RefreshTokenSession token) {
        return repository.saveAndFlush(RefreshTokenEntity.from(token)).toDomain();
    }

    @Override
    public Optional<RefreshTokenSession> lockByTokenHash(String tokenHash) {
        return repository.lockByTokenHash(tokenHash).map(RefreshTokenEntity::toDomain);
    }

    @Override
    public List<RefreshTokenSession> lockByFamilyId(UUID familyId) {
        return repository.lockByFamilyId(familyId.toString()).stream()
                .map(RefreshTokenEntity::toDomain)
                .toList();
    }
}
