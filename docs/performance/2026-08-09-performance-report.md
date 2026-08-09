# JobRadar 로컬 성능 검증 보고서

측정일: 2026-08-09 (America/New_York)

## 결론

이번 로컬 측정에서는 설계 목표인 검색 API p95 300ms 이하와 일반 조회 API p95 200ms 이하를 모두 만족했다. 결과는 개발 장비의 localhost 측정값이며 운영 SLO나 클라우드 환경 성능으로 해석하지 않는다.

| 시나리오 | 데이터 | 요청 / 동시성 | p50 | p95 | p99 | 목표 |
|---|---:|---:|---:|---:|---:|---:|
| Elasticsearch 검색, 캐시 미스 | 공고 1,000,000건 | 200 / 10 | 16.938ms | 48.082ms | 111.326ms | 300ms 이하 |
| Elasticsearch 검색, Redis 캐시 히트 | 공고 1,000,000건 | 500 / 25 | 2.042ms | 3.451ms | 11.906ms | 300ms 이하 |
| MySQL 공고 cursor 목록 100건 | 공고 1,000,000건 | 500 / 25 | 4.347ms | 7.842ms | 31.353ms | 200ms 이하 |
| MySQL 공고 단건 조회 | 공고 1,000,000건 | 500 / 25 | 3.809ms | 7.563ms | 29.868ms | 200ms 이하 |

## 측정 환경

- Mac Studio, Apple M4 Max, 메모리 36GB
- JDK 21.0.11, Spring Boot 4.1.0
- MySQL 8.4.10, InnoDB buffer pool 128MiB
- Elasticsearch 9.4.2 + Nori, 단일 노드, heap 2GiB
- Redis 8.8.1
- API와 데이터 저장소 모두 localhost 또는 Docker Desktop 내부 네트워크
- HTTP 측정 도구: `curl` 병렬 실행, 연결 설정과 응답 역직렬화 시간을 포함한 wall-clock 시간

검색 캐시 미스는 서로 다른 `companyId`를 사용해 Redis 키를 분리했다. 캐시 히트는 동일한 검색 조건을 먼저 적재한 후 반복했다. 일반 목록은 offset이 아니라 `afterId` cursor와 100건 제한을 사용했다.

## 대용량 데이터 생성

- MySQL 대표 성능 스키마: 공고 1,000,000건, 공고-기술 연결 10,000,000건
- MySQL 데이터 생성 시간: 18초
- 실제 API 스키마: 기업 1,000건, 공고 1,000,000건
- 실제 API 스키마 데이터 생성 시간: 9초
- Elasticsearch Nori 인덱스: 공고 1,000,000건
- Elasticsearch bulk 색인 및 refresh 시간: 27.7초
- 색인 후 `_count`와 API 검색 결과에서 각각 1,000,000건과 OPEN 900,000건을 확인했다.

## MySQL 실행 계획 비교

### 기업별 최신 공고 50건

인덱스 전에는 1,000,000행 table scan과 filesort가 발생해 실제 실행 시간이 611ms였다. `(company_id, status, published_at DESC, id)` 인덱스 적용 후 1,000행 범위 중 50행만 읽는 index lookup으로 바뀌어 3.04ms가 됐다.

### 특정 기술의 공고 수

인덱스 전에는 기본 키를 통해 10,000,000개 연결을 모두 스캔해 1296ms가 걸렸다. `(skill_id, job_posting_id)` 인덱스 적용 후 50,000행 covering index lookup으로 바뀌어 5.16ms가 됐다.

| 쿼리 | 인덱스 전 | 인덱스 후 | 개선 배수 |
|---|---:|---:|---:|
| 기업별 최신 공고 | 611ms | 3.04ms | 약 201배 |
| 특정 기술 공고 수 | 1296ms | 5.16ms | 약 251배 |

## 안정성 관찰

100만 문서 색인과 첫 번째 검색 부하는 정상 완료됐다. 이후 동일 Docker Desktop에서 별도 Elasticsearch 두 개, MySQL, Kafka, Redis, Grafana, Prometheus와 여러 Testcontainers 통합 테스트를 동시에 실행했을 때 성능 전용 Elasticsearch가 OOM으로 한 차례 종료됐다. 테스트 부하가 끝난 후 컨테이너를 재기동했으며 100만 문서가 보존된 상태에서 같은 검색을 다시 측정해 위 결과를 얻었다.

따라서 2GiB heap 설정은 단독 성능 실험에는 충분했지만 전체 개발 스택과 병렬 통합 테스트를 동시에 수행하는 구성에는 여유가 없다. CI 성능 작업은 기능 테스트 작업과 분리하고, Elasticsearch container memory와 heap을 함께 명시해야 한다.

## 재현 방법

MySQL 실행 계획 실험은 운영 스키마를 건드리지 않고 이름이 `jobradar_perf_YYYYMMDD` 형식인 일회용 데이터베이스만 사용한다.

```bash
./ops/performance/run-mysql-plan.sh
```

API p95 측정기는 URL의 `{{i}}`를 요청 번호로 치환할 수 있다.

```bash
./ops/performance/http-p95.sh \
  'http://localhost:8080/api/postings?afterId={{i}}&size=100' 500 25
```

로컬 전용 Elasticsearch가 준비되고 API가 한 번 검색해 매핑과 alias를 생성한 뒤 다음 명령으로 대용량 문서를 넣을 수 있다.

```bash
./ops/performance/seed-elasticsearch.py \
  --endpoint http://127.0.0.1:9201 \
  --count 1000000 \
  --batch-size 5000
```

`seed-elasticsearch.py`는 실수로 원격 클러스터에 쓰지 못하도록 `localhost`와 `127.0.0.1` HTTP endpoint만 허용한다.
