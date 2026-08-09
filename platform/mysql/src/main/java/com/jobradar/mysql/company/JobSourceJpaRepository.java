package com.jobradar.mysql.company;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface JobSourceJpaRepository extends JpaRepository<JobSourceEntity, Long> {

    List<JobSourceEntity> findByEnabledTrueAndNextCrawlAtLessThanEqualOrderByNextCrawlAtAsc(
            Instant now, Pageable pageable);
}
