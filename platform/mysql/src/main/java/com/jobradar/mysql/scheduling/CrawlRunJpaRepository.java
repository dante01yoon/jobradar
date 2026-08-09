package com.jobradar.mysql.scheduling;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface CrawlRunJpaRepository extends JpaRepository<CrawlRunEntity, Long> {

    Optional<CrawlRunEntity> findByJobSourceIdAndGeneration(long jobSourceId, long generation);
}
