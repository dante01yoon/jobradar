CREATE TABLE notification_schedules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    cadence VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_schedules_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_notification_schedules_user UNIQUE (user_id)
);

CREATE TABLE user_job_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    job_posting_id BIGINT NOT NULL,
    source_event_id CHAR(36) NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    posting_version BIGINT NOT NULL,
    title_snapshot VARCHAR(500) NOT NULL,
    posting_status VARCHAR(30) NOT NULL,
    read_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_job_alerts_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_job_alerts_posting FOREIGN KEY (job_posting_id) REFERENCES job_postings (id),
    CONSTRAINT uk_user_job_alerts_source_event UNIQUE (user_id, source_event_id),
    INDEX idx_user_job_alerts_inbox (user_id, read_at, created_at DESC),
    INDEX idx_user_job_alerts_posting (job_posting_id, posting_version)
);
