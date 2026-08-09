CREATE TABLE notification_channels (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    channel_type VARCHAR(30) NOT NULL,
    encrypted_destination TEXT NOT NULL,
    masked_destination VARCHAR(500) NOT NULL,
    key_version INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_channels_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_notification_channels_user_type UNIQUE (user_id, channel_type),
    INDEX idx_notification_channels_active (user_id, status)
);

CREATE TABLE notification_deliveries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    user_job_alert_id BIGINT NOT NULL,
    channel_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    next_retry_at DATETIME(6) NULL,
    provider_message_id VARCHAR(500) NULL,
    last_error_code VARCHAR(100) NULL,
    sent_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_deliveries_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notification_deliveries_alert FOREIGN KEY (user_job_alert_id) REFERENCES user_job_alerts (id),
    CONSTRAINT fk_notification_deliveries_channel FOREIGN KEY (channel_id) REFERENCES notification_channels (id),
    CONSTRAINT uk_notification_deliveries_alert_channel UNIQUE (user_job_alert_id, channel_id),
    INDEX idx_notification_deliveries_retry (status, next_retry_at)
);

CREATE TABLE notification_delivery_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    notification_delivery_id BIGINT NOT NULL,
    user_job_alert_id BIGINT NOT NULL,
    channel_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_delivery_items_delivery
        FOREIGN KEY (notification_delivery_id) REFERENCES notification_deliveries (id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_delivery_items_alert
        FOREIGN KEY (user_job_alert_id) REFERENCES user_job_alerts (id),
    CONSTRAINT fk_notification_delivery_items_channel
        FOREIGN KEY (channel_id) REFERENCES notification_channels (id),
    CONSTRAINT uk_notification_delivery_items_alert_channel UNIQUE (user_job_alert_id, channel_id),
    INDEX idx_notification_delivery_items_delivery (notification_delivery_id)
);
