ALTER TABLE notification_deliveries
    ADD COLUMN claim_token CHAR(36) NULL AFTER next_retry_at,
    ADD COLUMN claim_until DATETIME(6) NULL AFTER claim_token,
    ADD INDEX idx_notification_deliveries_claim (status, next_retry_at, claim_until);
