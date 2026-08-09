CREATE TABLE companies (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_companies_normalized_name UNIQUE (normalized_name)
);

CREATE TABLE job_sources (
    id BIGINT NOT NULL AUTO_INCREMENT,
    company_id BIGINT NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    external_company_key VARCHAR(200) NOT NULL,
    configuration JSON NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    crawl_interval_seconds BIGINT NOT NULL,
    next_crawl_at DATETIME(6) NOT NULL,
    lease_owner VARCHAR(100) NULL,
    lease_until DATETIME(6) NULL,
    last_scheduled_generation BIGINT NOT NULL DEFAULT 0,
    last_applied_generation BIGINT NOT NULL DEFAULT 0,
    consecutive_failures INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_job_sources_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT uk_job_sources_type_company_key UNIQUE (source_type, external_company_key),
    CONSTRAINT ck_job_sources_interval_positive CHECK (crawl_interval_seconds > 0),
    CONSTRAINT ck_job_sources_generations CHECK (
        last_scheduled_generation >= 0
        AND last_applied_generation >= 0
        AND last_applied_generation <= last_scheduled_generation
    ),
    CONSTRAINT ck_job_sources_lease_pair CHECK (
        (lease_owner IS NULL AND lease_until IS NULL)
        OR (lease_owner IS NOT NULL AND lease_until IS NOT NULL)
    ),
    INDEX idx_job_sources_due (enabled, next_crawl_at),
    INDEX idx_job_sources_lease_until (lease_until)
);

CREATE TABLE crawl_runs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_source_id BIGINT NOT NULL,
    generation BIGINT NOT NULL,
    correlation_id CHAR(36) NOT NULL,
    status VARCHAR(30) NOT NULL,
    result VARCHAR(30) NULL,
    item_count INT NOT NULL DEFAULT 0,
    adapter_version VARCHAR(100) NULL,
    processing_cursor BIGINT NOT NULL DEFAULT 0,
    processing_owner VARCHAR(100) NULL,
    processing_lease_until DATETIME(6) NULL,
    error_code VARCHAR(100) NULL,
    error_message VARCHAR(1000) NULL,
    requested_at DATETIME(6) NOT NULL,
    collection_started_at DATETIME(6) NULL,
    collected_at DATETIME(6) NULL,
    processed_at DATETIME(6) NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_crawl_runs_source FOREIGN KEY (job_source_id) REFERENCES job_sources (id),
    CONSTRAINT uk_crawl_runs_source_generation UNIQUE (job_source_id, generation),
    CONSTRAINT ck_crawl_runs_generation_positive CHECK (generation > 0),
    INDEX idx_crawl_runs_status_updated (status, updated_at)
);

CREATE TABLE collected_posting_staging (
    id BIGINT NOT NULL AUTO_INCREMENT,
    crawl_run_id BIGINT NOT NULL,
    source_item_key VARCHAR(255) NOT NULL,
    external_posting_id VARCHAR(255) NULL,
    source_url VARCHAR(2000) NOT NULL,
    apply_url VARCHAR(2000) NULL,
    title VARCHAR(500) NOT NULL,
    description MEDIUMTEXT NOT NULL,
    location_text VARCHAR(500) NULL,
    career_text VARCHAR(300) NULL,
    employment_type VARCHAR(100) NULL,
    published_at DATETIME(6) NULL,
    expires_at DATETIME(6) NULL,
    raw_payload JSON NULL,
    processed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_staging_crawl_run FOREIGN KEY (crawl_run_id) REFERENCES crawl_runs (id),
    CONSTRAINT uk_staging_run_source_key UNIQUE (crawl_run_id, source_item_key),
    INDEX idx_staging_run_id (crawl_run_id, id)
);

CREATE TABLE job_postings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    company_id BIGINT NOT NULL,
    title VARCHAR(500) NOT NULL,
    description MEDIUMTEXT NOT NULL,
    location_text VARCHAR(500) NULL,
    career_min INT NULL,
    career_max INT NULL,
    employment_type VARCHAR(100) NULL,
    published_at DATETIME(6) NULL,
    expires_at DATETIME(6) NULL,
    status VARCHAR(20) NOT NULL,
    posting_version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_job_postings_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT ck_job_postings_version_positive CHECK (posting_version > 0),
    INDEX idx_job_postings_company_status_published (company_id, status, published_at DESC),
    INDEX idx_job_postings_status_expires (status, expires_at),
    INDEX idx_job_postings_posting_version (posting_version)
);

CREATE TABLE job_posting_sources (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_posting_id BIGINT NOT NULL,
    job_source_id BIGINT NOT NULL,
    external_posting_id VARCHAR(255) NULL,
    source_item_key VARCHAR(255) NOT NULL,
    canonical_url VARCHAR(2000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    identity_fingerprint CHAR(64) NOT NULL,
    content_hash CHAR(64) NOT NULL,
    last_seen_generation BIGINT NOT NULL,
    first_seen_at DATETIME(6) NOT NULL,
    last_seen_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_posting_sources_posting FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT fk_posting_sources_source FOREIGN KEY (job_source_id) REFERENCES job_sources (id),
    CONSTRAINT uk_posting_sources_source_key UNIQUE (job_source_id, source_item_key),
    CONSTRAINT uk_posting_sources_external_id UNIQUE (job_source_id, external_posting_id),
    INDEX idx_posting_sources_canonical_url (job_source_id, canonical_url(255)),
    INDEX idx_posting_sources_status_generation (job_source_id, status, last_seen_generation),
    INDEX idx_posting_sources_posting_seen (job_posting_id, last_seen_at)
);

CREATE TABLE crawl_observations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    crawl_run_id BIGINT NOT NULL,
    job_source_id BIGINT NOT NULL,
    job_posting_source_id BIGINT NOT NULL,
    source_item_key VARCHAR(255) NOT NULL,
    staging_id BIGINT NOT NULL,
    observed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_observations_run FOREIGN KEY (crawl_run_id) REFERENCES crawl_runs (id),
    CONSTRAINT fk_observations_source FOREIGN KEY (job_source_id) REFERENCES job_sources (id),
    CONSTRAINT fk_observations_posting_source FOREIGN KEY (job_posting_source_id) REFERENCES job_posting_sources (id),
    CONSTRAINT fk_observations_staging FOREIGN KEY (staging_id) REFERENCES collected_posting_staging (id),
    CONSTRAINT uk_observations_run_source_key UNIQUE (crawl_run_id, job_source_id, source_item_key),
    INDEX idx_observations_posting_observed (job_posting_source_id, observed_at DESC)
);

CREATE TABLE job_posting_snapshots (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_posting_id BIGINT NOT NULL,
    posting_version BIGINT NOT NULL,
    content_hash CHAR(64) NOT NULL,
    snapshot_payload JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_snapshots_posting FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT uk_snapshots_posting_version UNIQUE (job_posting_id, posting_version)
);

CREATE TABLE outbox_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id CHAR(36) NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    event_version INT NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    correlation_id CHAR(36) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    aggregate_version BIGINT NOT NULL,
    payload JSON NOT NULL,
    status VARCHAR(30) NOT NULL,
    available_at DATETIME(6) NOT NULL,
    claimed_by VARCHAR(100) NULL,
    claim_until DATETIME(6) NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    published_at DATETIME(6) NULL,
    last_error TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_outbox_event_id UNIQUE (event_id),
    CONSTRAINT uk_outbox_aggregate_event UNIQUE (
        aggregate_type,
        aggregate_id,
        aggregate_version,
        event_type
    ),
    CONSTRAINT ck_outbox_versions_positive CHECK (event_version > 0 AND aggregate_version > 0),
    CONSTRAINT ck_outbox_claim_pair CHECK (
        (claimed_by IS NULL AND claim_until IS NULL)
        OR (claimed_by IS NOT NULL AND claim_until IS NOT NULL)
    ),
    INDEX idx_outbox_status_available (status, available_at),
    INDEX idx_outbox_claim_until (claim_until)
);

CREATE TABLE processed_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    consumer_name VARCHAR(150) NOT NULL,
    event_id CHAR(36) NOT NULL,
    processed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_processed_consumer_event UNIQUE (consumer_name, event_id)
);
