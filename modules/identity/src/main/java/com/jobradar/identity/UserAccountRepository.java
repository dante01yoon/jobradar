package com.jobradar.identity;

import java.util.Optional;

public interface UserAccountRepository {

    UserAccount save(UserAccount user);

    Optional<UserAccount> findById(long id);

    Optional<UserAccount> findByNormalizedEmail(String normalizedEmail);

    Optional<UserAccount> lockById(long id);
}
