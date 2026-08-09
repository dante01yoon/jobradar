CREATE INDEX idx_job_postings_created_company
    ON job_postings (created_at, company_id);

CREATE INDEX idx_watch_subscriptions_enabled_company_user
    ON watch_subscriptions (enabled, company_id, user_id);
