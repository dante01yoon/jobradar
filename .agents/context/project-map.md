# JobRadar 프로젝트 지도

## 한눈에 보는 구조

```text
외부 채용 source
    ↓ adapters
collector-worker → MySQL staging → Kafka reference event
                                      ↓
                              processing-worker
                                      ↓
                         MySQL canonical posting
                           ↓        ↓         ↓
                    notification  search   analytics
                       worker      worker    worker
                           ↓        ↓         ↓
                     inbox/외부    Elasticsearch 통계 projection
```

MySQL이 원본이고 Kafka는 변경 전달, Redis와 Elasticsearch는 재생성 가능한 보조 상태다.

## 실행 애플리케이션

| 경로 | 책임 | 주요 의존성 |
|---|---|---|
| `applications/api-server` | 사용자·관리자 HTTP API, 인증, 검색·통계 조회 | MySQL, Redis, Elasticsearch, Kafka |
| `applications/scheduler-worker` | 관심도와 수집 주기에 따른 crawl lease 선점 | MySQL |
| `applications/collector-worker` | source 호출, rate limit, staging 저장과 완료 event | MySQL, Redis, Kafka |
| `applications/processing-worker` | staging을 canonical 공고·source 상태로 반영 | MySQL, Kafka |
| `applications/outbox-relay` | 미발행 Outbox event를 Kafka에 전달 | MySQL, Kafka |
| `applications/notification-worker` | 내부 알림함, email·Discord delivery와 digest | MySQL, Kafka, SMTP/Discord |
| `applications/search-worker` | 공고 event를 version 순서로 검색 색인에 반영 | MySQL, Kafka, Elasticsearch |
| `applications/analytics-worker` | 기술·경력·기업·지역 통계 projection 갱신 | MySQL, Kafka |

애플리케이션은 조립과 프로세스 경계를 소유한다. 재사용할 도메인 규칙을 application package에 숨기지 않는다.

## 도메인 모듈

| 경로 | 책임 |
|---|---|
| `modules/company` | 기업과 채용 source 설정 |
| `modules/scheduling` | crawl run, generation, lease와 우선순위 |
| `modules/collection` | 수집 batch와 staging 계약 |
| `modules/posting` | canonical 공고, identity, version과 source 상태 |
| `modules/outbox` | transaction과 함께 기록되는 event |
| `modules/identity` | 사용자, 자격 증명, token과 암호화 경계 |
| `modules/subscription` | 관심 조건과 알림 구독 |
| `modules/notification` | inbox, delivery 상태, lease와 digest |
| `modules/search` | 검색 문서, alias와 reindex 계약 |
| `modules/analytics` | 통계 projection과 조회 |
| `modules/cache` | cache key·TTL 정책 |
| `modules/deadletter` | 실패 event 보존과 replay 계약 |

도메인 모듈은 실행 애플리케이션에 의존하지 않는다. 기술별 client나 외부 payload 형식을 도메인 public API로 노출하지 않는다.

## 어댑터

| 경로 | 책임 |
|---|---|
| `adapters/source-api` | 공식 Ashby·Greenhouse API 응답 변환 |
| `adapters/source-document` | RSS·HTML 문서의 안전한 파싱과 변환 |
| `adapters/source-fixture` | 결정적인 로컬 source fixture |

모든 source adapter는 collection의 공통 입력 계약을 만족해야 한다. SSRF, XXE, path traversal, payload 크기와 timeout을 adapter 경계에서 통제한다.

## 플랫폼 모듈

| 경로 | 책임 |
|---|---|
| `platform/mysql` | datasource, Flyway, JDBC/JPA 영속성 기반 |
| `platform/kafka` | topic, producer·consumer와 DLQ 연결 |
| `platform/redis` | cache와 원자적 source rate limiter |
| `platform/observability` | clock, metric과 공통 관측 설정 |

플랫폼은 기술 연결을 제공하지만 도메인 정책의 소유자가 아니다.

## 검증 모듈

- `tests/architecture`: Spring Modulith와 모듈 의존 경계를 검증한다.
- `tests/integration`: MySQL·Kafka 등 여러 구성 요소를 잇는 계약을 검증한다.
- 각 module/application의 test source: 해당 경계의 단위·통합 동작을 검증한다.
- opt-in live tests: 실제 source, Elasticsearch, Redis 호환성을 확인하며 기본 test에서는 skip한다.

## 데이터 소유권과 순서

- MySQL canonical row가 최종 기준이다.
- `collected_posting_staging`은 처리 전 수집 결과이며 canonical 원본이 아니다.
- Kafka event는 `crawlRunId` 같은 reference를 전달하고 consumer가 MySQL에서 데이터를 읽는다.
- Outbox와 consumer event ID는 publish·consume 중복을 제거한다.
- `crawlGeneration`은 늦게 도착한 이전 crawl이 source 상태를 되돌리는 것을 막는다.
- `postingVersion`은 검색·통계·알림 projection의 역전 적용을 막는다.
- Redis cache는 삭제 가능하고 원본에서 다시 채울 수 있다.
- Elasticsearch index는 MySQL에서 alias 기반으로 재색인할 수 있다.

## 변경 위치 선택

- 도메인 불변식 변경: 먼저 해당 `modules/*`
- 새로운 외부 source 형식: `adapters/*`와 collection contract test
- 프로세스 wiring·port·schedule: `applications/*`
- broker·database·cache client 설정: `platform/*`
- 여러 경계를 가로지르는 회귀: `tests/integration`
- 의존 방향 변경: `tests/architecture`

경계가 불분명하면 구현 전에 [`../../2026-08-08-jobradar-design.md`](../../2026-08-08-jobradar-design.md)와 `settings.gradle.kts`를 다시 확인한다.
