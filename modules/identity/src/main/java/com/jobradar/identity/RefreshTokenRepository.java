package com.jobradar.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

    RefreshTokenSession save(RefreshTokenSession token);

    Optional<RefreshTokenSession> lockByTokenHash(String tokenHash);

    List<RefreshTokenSession> lockByFamilyId(UUID familyId);
}
