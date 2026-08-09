CREATE TABLE watch_subscriptions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    location_filter VARCHAR(500) NULL,
    career_min INT NULL,
    career_max INT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_watch_subscriptions_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_watch_subscriptions_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT uk_watch_subscriptions_user_company UNIQUE (user_id, company_id),
    CONSTRAINT ck_watch_subscriptions_career CHECK (
        (career_min IS NULL OR career_min >= 0)
        AND (career_max IS NULL OR career_max >= 0)
        AND (career_min IS NULL OR career_max IS NULL OR career_min <= career_max)
    ),
    INDEX idx_watch_subscriptions_company_enabled (company_id, enabled),
    INDEX idx_watch_subscriptions_user_enabled (user_id, enabled)
);

CREATE TABLE watch_job_roles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    watch_subscription_id BIGINT NOT NULL,
    role_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_watch_job_roles_subscription
        FOREIGN KEY (watch_subscription_id) REFERENCES watch_subscriptions (id) ON DELETE CASCADE,
    CONSTRAINT uk_watch_job_roles_name UNIQUE (watch_subscription_id, role_name)
);

CREATE TABLE watch_skills (
    id BIGINT NOT NULL AUTO_INCREMENT,
    watch_subscription_id BIGINT NOT NULL,
    skill_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_watch_skills_subscription
        FOREIGN KEY (watch_subscription_id) REFERENCES watch_subscriptions (id) ON DELETE CASCADE,
    CONSTRAINT uk_watch_skills_name UNIQUE (watch_subscription_id, skill_name)
);
