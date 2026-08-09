CREATE TABLE dead_letter_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    original_topic VARCHAR(249) NOT NULL,
    original_partition INT NOT NULL,
    original_offset BIGINT NOT NULL,
    consumer_group VARCHAR(255) NOT NULL,
    event_id CHAR(36) NULL,
    message_key VARCHAR(500) NULL,
    payload MEDIUMTEXT NOT NULL,
    exception_class VARCHAR(500) NOT NULL,
    failure_message VARCHAR(1000) NULL,
    retry_count INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    replay_claim_until DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    replayed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_dead_letter_source
        UNIQUE (consumer_group, original_topic, original_partition, original_offset),
    INDEX idx_dead_letter_status_created (status, created_at DESC),
    INDEX idx_dead_letter_event_id (event_id)
);
