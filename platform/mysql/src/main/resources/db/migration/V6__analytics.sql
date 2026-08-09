CREATE TABLE skills (
    id BIGINT NOT NULL AUTO_INCREMENT,
    canonical_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_skills_canonical_name UNIQUE (canonical_name)
);

CREATE TABLE analytics_posting_state (
    job_posting_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    location VARCHAR(300) NULL,
    career_min INT NULL,
    career_max INT NULL,
    status VARCHAR(30) NOT NULL,
    posting_version BIGINT NOT NULL,
    published_at DATETIME(6) NULL,
    projected_at DATETIME(6) NOT NULL,
    PRIMARY KEY (job_posting_id),
    CONSTRAINT fk_analytics_posting_state_posting
        FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT fk_analytics_posting_state_company
        FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_analytics_posting_state_company_status (company_id, status),
    INDEX idx_analytics_posting_state_region_status (location, status),
    INDEX idx_analytics_posting_state_career_status (career_min, career_max, status)
);

CREATE TABLE posting_skills (
    job_posting_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    PRIMARY KEY (job_posting_id, skill_id),
    CONSTRAINT fk_posting_skills_posting
        FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT fk_posting_skills_skill
        FOREIGN KEY (skill_id) REFERENCES skills (id),
    INDEX idx_posting_skills_skill_posting (skill_id, job_posting_id)
);

CREATE TABLE analytics_posting_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source_event_id CHAR(36) NOT NULL,
    job_posting_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    posting_version BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_analytics_posting_events_source UNIQUE (source_event_id),
    CONSTRAINT fk_analytics_posting_events_posting
        FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT fk_analytics_posting_events_company
        FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_analytics_posting_events_company_time (company_id, occurred_at),
    INDEX idx_analytics_posting_events_type_time (event_type, occurred_at)
);

CREATE TABLE daily_skill_stats (
    stat_date DATE NOT NULL,
    skill_id BIGINT NOT NULL,
    open_posting_count BIGINT NOT NULL,
    computed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (stat_date, skill_id),
    CONSTRAINT fk_daily_skill_stats_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    INDEX idx_daily_skill_stats_rank (stat_date, open_posting_count DESC)
);
