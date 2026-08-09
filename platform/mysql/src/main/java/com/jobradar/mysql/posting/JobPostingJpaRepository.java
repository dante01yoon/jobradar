package com.jobradar.mysql.posting;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface JobPostingJpaRepository extends JpaRepository<JobPostingEntity, Long> {

    List<JobPostingEntity> findByIdGreaterThanOrderByIdAsc(long afterId, Pageable pageable);
}
