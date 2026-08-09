# 데이터와 메시징 변경 체크리스트

schema, transaction, scheduler, 수집, Kafka, Outbox, consumer, Redis, Elasticsearch, 통계 또는 알림 projection을 변경할 때 사용한다.

## 데이터 소유권

- [ ] MySQL canonical row가 최종 원본으로 유지되는가?
- [ ] staging, Redis와 Elasticsearch를 원본으로 간주하는 경로가 생기지 않았는가?
- [ ] source별 상태와 통합 공고 identity가 분리되는가?
- [ ] partial crawl이 보이지 않은 공고를 종료시키지 않는가?
- [ ] 원본에서 cache·검색·통계를 다시 만들 수 있는가?

## Transaction과 Outbox

- [ ] 도메인 상태와 Outbox event가 같은 transaction에서 기록되는가?
- [ ] commit 실패 시 event만 남거나 상태만 남지 않는가?
- [ ] relay lease와 publish retry가 worker crash 후 복구되는가?
- [ ] 동일 Outbox event가 여러 번 publish돼도 consumer 결과가 같은가?
- [ ] Outbox backlog를 관측하고 안전하게 재처리할 수 있는가?

## Kafka event 계약

- [ ] event에 큰 수집 본문 대신 `crawlRunId` 또는 aggregate reference만 포함되는가?
- [ ] event ID, type, occurred time과 schema version이 명확한가?
- [ ] producer와 consumer가 배포 순서 중에도 호환되는가?
- [ ] unknown field 추가와 누락 field를 안전하게 처리하는가?
- [ ] poison event가 MySQL DLQ와 `.DLT` topic에 원인과 함께 보존되는가?

## 멱등성과 순서

- [ ] consumer inbox 또는 unique key가 동일 event ID 중복을 막는가?
- [ ] `crawlGeneration`이 이전 crawl의 늦은 완료를 무시하는가?
- [ ] `postingVersion`이 검색·통계·알림의 역전 적용을 막는가?
- [ ] 중복 event 처리 중 일부 side effect만 반복되지 않는가?
- [ ] DLQ replay가 같은 idempotency key를 보존하는가?
- [ ] 세 번 이상 같은 입력을 처리하는 반복 테스트가 있는가?

## Lease, retry와 시간

- [ ] row 선점이 `FOR UPDATE SKIP LOCKED` 또는 동등한 배타성을 보장하는가?
- [ ] lease owner, expiry와 heartbeat가 UTC 기준으로 일관적인가?
- [ ] worker crash 후 lease가 만료되어 재선점되는가?
- [ ] 명확한 실패만 backoff retry하고 결과 불명 상태를 구분하는가?
- [ ] retry 폭주와 무한 poison loop를 막는 상한 또는 DLQ가 있는가?

## Flyway migration

- [ ] 새 version 파일로 추가했는가?
- [ ] 이미 적용된 migration을 수정하거나 이름을 바꾸지 않았는가?
- [ ] 기존 row를 위한 default, nullable 전환 또는 backfill 순서가 안전한가?
- [ ] index·constraint 생성이 예상 데이터량에서 감당 가능한가?
- [ ] 이전 application과 새 schema의 혼재 구간이 안전한가?
- [ ] rollback보다 forward-fix가 필요한 경우 명시했는가?

## Redis

- [ ] 조회 cache 장애는 원본 조회로 fail-open하는가?
- [ ] 외부 source rate limiter 장애는 과호출을 막도록 fail-closed하는가?
- [ ] cache key에 사용자·검색 조건·version이 충분히 반영되는가?
- [ ] TTL과 invalidation이 stale 허용 범위와 맞는가?
- [ ] token bucket 갱신이 원자적인가?

## Elasticsearch와 projection

- [ ] external version이 낮은 문서를 거부하는가?
- [ ] read/write alias와 dual-write reindex 계약이 유지되는가?
- [ ] index 손실 후 MySQL에서 재색인할 수 있는가?
- [ ] single-node yellow 상태와 실제 shard 실패를 구분하는가?
- [ ] projection 실패가 canonical transaction을 되돌리거나 막지 않는가?

## 알림 결과

- [ ] inbox unique key가 사용자·subscription·posting 중복을 막는가?
- [ ] 성공이 확정된 경우만 `SENT`로 기록하는가?
- [ ] timeout 등 결과 불명은 `UNKNOWN`으로 남는가?
- [ ] `UNKNOWN`은 운영자 확인 없이 자동 중복 발송하지 않는가?
- [ ] email·Discord delivery lease가 만료 후 안전하게 재개되는가?

## 검증 증거

- [ ] MySQL Testcontainers로 transaction·constraint·동시성을 검증했는가?
- [ ] Kafka duplicate·ordering·DLQ test를 실행했는가?
- [ ] Redis·Elasticsearch live test가 필요하면 별도 실행하고 표시했는가?
- [ ] 반복 E2E에서 canonical row, version과 알림 수가 증가하지 않는가?
- [ ] `.agents/scripts/verify-full.sh`를 실행했는가?
