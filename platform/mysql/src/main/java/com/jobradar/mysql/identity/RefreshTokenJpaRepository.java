package com.jobradar.mysql.identity;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, Long> {

    @Query(
            value = "SELECT * FROM refresh_tokens WHERE token_hash = :tokenHash FOR UPDATE",
            nativeQuery = true)
    Optional<RefreshTokenEntity> lockByTokenHash(@Param("tokenHash") String tokenHash);

    @Query(
            value = "SELECT * FROM refresh_tokens WHERE family_id = :familyId ORDER BY id FOR UPDATE",
            nativeQuery = true)
    List<RefreshTokenEntity> lockByFamilyId(@Param("familyId") String familyId);
}
