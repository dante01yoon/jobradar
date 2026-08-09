#!/bin/sh
set -eu

PERF_DATABASE=${PERF_DATABASE:-jobradar_perf_20260809}
MYSQL_CONTAINER=${MYSQL_CONTAINER:-jobradar-mysql-1}
MYSQL_ROOT_PASSWORD=${MYSQL_ROOT_PASSWORD:-jobradar-root-local}

case "$PERF_DATABASE" in
  jobradar_perf_[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]) ;;
  *)
    echo "PERF_DATABASE must match jobradar_perf_YYYYMMDD" >&2
    exit 2
    ;;
esac

if ! docker inspect "$MYSQL_CONTAINER" >/dev/null 2>&1; then
  echo "MySQL container not found: $MYSQL_CONTAINER" >&2
  exit 2
fi

mysql_exec() {
  docker exec -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" "$MYSQL_CONTAINER" \
    mysql --user=root --batch --raw "$@"
}

started_at=$(date +%s)
sed "s/{{PERF_DATABASE}}/$PERF_DATABASE/g" \
  ops/performance/mysql-million-dataset.sql \
  | docker exec -i -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" "$MYSQL_CONTAINER" \
      mysql --user=root --batch --raw
seed_seconds=$(($(date +%s) - started_at))

echo "dataset_counts"
mysql_exec "$PERF_DATABASE" --execute="
  SELECT
    (SELECT COUNT(*) FROM perf_job_postings) AS postings,
    (SELECT COUNT(*) FROM perf_posting_skills) AS posting_skills;"

echo "before_posting_index"
mysql_exec "$PERF_DATABASE" --execute="EXPLAIN ANALYZE
  SELECT id, title, location
  FROM perf_job_postings
  WHERE company_id = 42 AND status = 'OPEN'
  ORDER BY published_at DESC
  LIMIT 50;"

echo "before_skill_index"
mysql_exec "$PERF_DATABASE" --execute="EXPLAIN ANALYZE
  SELECT COUNT(*)
  FROM perf_posting_skills
  WHERE skill_id = 42;"

mysql_exec "$PERF_DATABASE" --execute="
  CREATE INDEX idx_perf_postings_company_status_published
    ON perf_job_postings (company_id, status, published_at DESC, id);
  CREATE INDEX idx_perf_posting_skills_skill_posting
    ON perf_posting_skills (skill_id, job_posting_id);
  ANALYZE TABLE perf_job_postings, perf_posting_skills;"

echo "after_posting_index"
mysql_exec "$PERF_DATABASE" --execute="EXPLAIN ANALYZE
  SELECT id, title, location
  FROM perf_job_postings
  WHERE company_id = 42 AND status = 'OPEN'
  ORDER BY published_at DESC
  LIMIT 50;"

echo "after_skill_index"
mysql_exec "$PERF_DATABASE" --execute="EXPLAIN ANALYZE
  SELECT COUNT(*)
  FROM perf_posting_skills
  WHERE skill_id = 42;"

echo "seed_seconds"
echo "$seed_seconds"
