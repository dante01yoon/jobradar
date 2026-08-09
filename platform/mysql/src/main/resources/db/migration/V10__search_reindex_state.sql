CREATE TABLE search_reindex_state (
    id TINYINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    target_index VARCHAR(255) NULL,
    started_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT chk_search_reindex_singleton CHECK (id = 1)
);

INSERT INTO search_reindex_state (id, status, version) VALUES (1, 'IDLE', 0);
