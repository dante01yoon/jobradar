USE {{PERF_API_DATABASE}};

INSERT INTO companies (id, name, normalized_name, created_at, version)
SELECT
    n + 1,
    CONCAT('Performance Company ', n + 1),
    CONCAT('performance-company-', n + 1),
    TIMESTAMP('2026-08-09 00:00:00'),
    0
FROM jobradar_perf_20260809.sequence_1000;

INSERT INTO job_postings (
    id,
    company_id,
    title,
    description,
    location_text,
    career_min,
    career_max,
    employment_type,
    published_at,
    expires_at,
    status,
    posting_version,
    created_at,
    updated_at,
    version
)
SELECT
    first.n * 1000 + second.n + 1,
    MOD(first.n * 1000 + second.n, 1000) + 1,
    CONCAT('Backend Engineer ', first.n * 1000 + second.n + 1),
    CONCAT('Java Spring Kafka MySQL Redis distributed systems role ', first.n * 1000 + second.n + 1),
    ELT(MOD(first.n * 1000 + second.n, 5) + 1, 'Seoul', 'New York', 'Remote', 'San Francisco', 'Atlanta'),
    MOD(first.n * 1000 + second.n, 8),
    MOD(first.n * 1000 + second.n, 8) + 3,
    'FULL_TIME',
    TIMESTAMP('2026-08-09 00:00:00') - INTERVAL MOD(first.n * 1000 + second.n, 3650) HOUR,
    NULL,
    IF(MOD(first.n * 1000 + second.n, 10) = 0, 'CLOSED', 'OPEN'),
    1,
    TIMESTAMP('2026-08-09 00:00:00'),
    TIMESTAMP('2026-08-09 00:00:00'),
    0
FROM jobradar_perf_20260809.sequence_1000 first
CROSS JOIN jobradar_perf_20260809.sequence_1000 second;

ANALYZE TABLE companies, job_postings;
