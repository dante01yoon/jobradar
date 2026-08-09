package com.jobradar.mysql.posting;

import org.springframework.data.jpa.repository.JpaRepository;

interface JobPostingJpaRepository extends JpaRepository<JobPostingEntity, Long> {}
