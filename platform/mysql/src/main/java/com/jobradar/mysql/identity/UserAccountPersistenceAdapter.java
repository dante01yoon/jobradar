package com.jobradar.mysql.identity;

import com.jobradar.identity.UserAccount;
import com.jobradar.identity.UserAccountRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class UserAccountPersistenceAdapter implements UserAccountRepository {

    private final UserAccountJpaRepository repository;

    public UserAccountPersistenceAdapter(UserAccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserAccount save(UserAccount user) {
        return repository.saveAndFlush(UserAccountEntity.from(user)).toDomain();
    }

    @Override
    public Optional<UserAccount> findById(long id) {
        return repository.findById(id).map(UserAccountEntity::toDomain);
    }

    @Override
    public Optional<UserAccount> findByNormalizedEmail(String normalizedEmail) {
        return repository.findByNormalizedEmail(normalizedEmail).map(UserAccountEntity::toDomain);
    }

    @Override
    public Optional<UserAccount> lockById(long id) {
        return repository.lockById(id).map(UserAccountEntity::toDomain);
    }
}
