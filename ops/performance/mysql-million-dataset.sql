DROP DATABASE IF EXISTS {{PERF_DATABASE}};
CREATE DATABASE {{PERF_DATABASE}} CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE {{PERF_DATABASE}};

CREATE TABLE digits (
    n TINYINT UNSIGNED NOT NULL PRIMARY KEY
);

INSERT INTO digits (n) VALUES (0), (1), (2), (3), (4), (5), (6), (7), (8), (9);

CREATE TABLE sequence_1000 (
    n SMALLINT UNSIGNED NOT NULL PRIMARY KEY
);

INSERT INTO sequence_1000 (n)
SELECT hundreds.n * 100 + tens.n * 10 + ones.n
FROM digits hundreds
CROSS JOIN digits tens
CROSS JOIN digits ones;

CREATE TABLE perf_job_postings (
    id BIGINT NOT NULL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description_text VARCHAR(512) NOT NULL,
    location VARCHAR(120) NOT NULL,
    career_min INT NOT NULL,
    career_max INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    published_at DATETIME(6) NOT NULL,
    posting_version BIGINT NOT NULL
) ENGINE=InnoDB;

INSERT INTO perf_job_postings (
    id,
    company_id,
    title,
    description_text,
    location,
    career_min,
    career_max,
    status,
    published_at,
    posting_version
)
SELECT
    first.n * 1000 + second.n + 1,
    MOD(first.n * 1000 + second.n, 1000) + 1,
    CONCAT('Backend Engineer ', first.n * 1000 + second.n + 1),
    CONCAT('Java Spring Kafka MySQL Redis distributed systems role ', first.n * 1000 + second.n + 1),
    ELT(MOD(first.n * 1000 + second.n, 5) + 1, 'Seoul', 'New York', 'Remote', 'San Francisco', 'Atlanta'),
    MOD(first.n * 1000 + second.n, 8),
    MOD(first.n * 1000 + second.n, 8) + 3,
    IF(MOD(first.n * 1000 + second.n, 10) = 0, 'CLOSED', 'OPEN'),
    TIMESTAMP('2026-08-09 00:00:00') - INTERVAL MOD(first.n * 1000 + second.n, 3650) HOUR,
    1
FROM sequence_1000 first
CROSS JOIN sequence_1000 second;

CREATE TABLE perf_posting_skills (
    job_posting_id BIGINT NOT NULL,
    skill_id SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (job_posting_id, skill_id)
) ENGINE=InnoDB;

INSERT INTO perf_posting_skills (job_posting_id, skill_id)
SELECT
    posting.id,
    MOD(posting.id + digit.n * 37, 200) + 1
FROM perf_job_postings posting
CROSS JOIN digits digit;

ANALYZE TABLE perf_job_postings, perf_posting_skills;
