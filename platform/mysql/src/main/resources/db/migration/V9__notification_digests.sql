CREATE TABLE notification_digest_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    channel_id BIGINT NOT NULL,
    cadence VARCHAR(30) NOT NULL,
    window_start DATETIME(6) NOT NULL,
    window_end DATETIME(6) NOT NULL,
    status VARCHAR(30) NOT NULL,
    notification_delivery_id BIGINT NULL,
    scheduled_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_digest_batches_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notification_digest_batches_channel
        FOREIGN KEY (channel_id) REFERENCES notification_channels (id),
    CONSTRAINT fk_notification_digest_batches_delivery
        FOREIGN KEY (notification_delivery_id) REFERENCES notification_deliveries (id),
    CONSTRAINT uk_notification_digest_batches_window
        UNIQUE (user_id, channel_id, cadence, window_start),
    INDEX idx_notification_digest_batches_status (status, scheduled_at)
);
