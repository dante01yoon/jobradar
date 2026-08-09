# JobRadar 기반 및 최소 수직 파이프라인 설계

- 상태: 승인됨
- 작성일: 2026-08-09
- 상위 설계: `2026-08-08-jobradar-design.md`
- 구현 범위: 단계 0과 `JobSource → CrawlRun → staging → JobPosting → Outbox` 최소 수직 흐름

## 1. 목적

이 설계의 목적은 빈 저장소에서 JobRadar의 핵심 불변식을 실제 코드와 자동 테스트로 증명하는 첫 번째 실행 가능한 기반을 만드는 것이다. 전체 제품을 한 번에 구현하지 않고, 이후 인증·알림·검색·분석 기능이 의존할 수 있는 수집 및 공고 처리 파이프라인을 먼저 완성한다.

첫 구현이 끝나면 다음 사실을 실행 가능한 코드로 증명할 수 있어야 한다.

1. 하나의 출처와 generation에는 하나의 CrawlRun만 생성된다.
2. Scheduler의 상태 변경과 `crawl.requested.v1` Outbox 생성은 하나의 트랜잭션이다.
3. 수집 결과는 Kafka payload가 아니라 MySQL staging에 저장된다.
4. 최신 generation만 공고 상태를 변경한다.
5. 같은 요청이나 완료 이벤트를 반복 처리해도 결과가 중복되지 않는다.
6. canonical 공고와 출처별 공고 상태는 분리된다.
7. 공고 변경과 후속 Outbox 생성은 하나의 트랜잭션이다.

## 2. 범위

### 2.1 포함

- Java 21 기반 Gradle 멀티프로젝트
- Spring Boot 실행 애플리케이션 5개
- Company, Scheduling, Collection, Posting, Outbox 도메인 모듈
- MySQL 8.4와 Flyway 스키마
- Kafka 이벤트 전달과 Transactional Outbox Relay
- 결정적인 Fixture 수집 어댑터
- Scheduler lease와 generation 할당
- Collector의 staging 저장
- Processor의 신규·변경·missing·종료·재오픈 처리
- `processed_events` 기반 DB 소비자 멱등성
- Actuator health 및 핵심 Micrometer 지표
- 단위, 아키텍처, MySQL/Kafka 통합 테스트
- Docker Compose 개발 환경과 GitHub Actions CI

### 2.2 제외

다음 기능은 이 기반 위에서 후속 구현 주기로 다룬다.

- 회원가입, 이메일 인증, JWT 및 Refresh Token
- 관심 기업·직무·기술 스택 API
- 이메일·Discord 외부 발송
- Elasticsearch 검색과 Redis 캐시
- 통계 API와 AI 이력서 분석
- 실제 기업 채용 페이지 어댑터

실제 기업 어댑터를 제외하는 이유는 파서 변경 가능성과 외부 호출 정책을 핵심 파이프라인 검증에서 분리하기 위해서다. Fixture 어댑터도 실제 어댑터와 동일한 `JobSourceAdapter` 계약을 사용한다.

## 3. 기술 기준

| 항목 | 고정 값 | 선택 이유 |
|---|---|---|
| Java | 21 | 장기 지원 버전과 원 설계 일치 |
| Gradle Wrapper | 9.6.1 | 로컬 Gradle 설치 없이 재현 가능한 빌드 |
| 빌드 DSL | Kotlin DSL | 멀티프로젝트 설정의 타입 안전성 |
| Spring Boot | 4.1.0 | 구현 시점 안정 버전 |
| Spring Modulith | 2.1.0 | 논리 모듈 검증과 문서화 |
| MySQL | 8.4.10 (`mysql:8.4.10`) | LTS 시스템 원본 저장소 |
| Kafka | 4.3.1 (`apache/kafka:4.3.1`) | 최소 한 번 이벤트 전달 실험 |
| 마이그레이션 | Flyway | 스키마 변경의 재현성과 검증 |
| 테스트 | JUnit 5, AssertJ, Testcontainers, ArchUnit | 도메인·DB·브로커·경계 검증 |

Gradle은 실행 JDK와 컴파일 JDK를 분리한다. Wrapper 자체는 현재 로컬 기본 JDK 26에서도 실행할 수 있지만 모든 Java 서브프로젝트는 toolchain 21로 컴파일하고 테스트한다.

## 4. 저장소 구조

```text
jobrador/
├── applications/
│   ├── api-server/
│   ├── scheduler-worker/
│   ├── collector-worker/
│   ├── processing-worker/
│   └── outbox-relay/
├── modules/
│   ├── company/
│   ├── scheduling/
│   ├── collection/
│   ├── posting/
│   └── outbox/
├── platform/
│   ├── mysql/
│   ├── kafka/
│   └── observability/
├── tests/
│   ├── architecture/
│   └── integration/
├── build-logic/
├── docs/
├── compose.yaml
└── settings.gradle.kts
```

### 4.1 의존성 규칙

- `applications/*`는 필요한 `modules/*`와 `platform/*`을 조립한다.
- `modules/*`는 다른 모듈의 공개 API에만 의존하며 `internal` 패키지를 참조하지 않는다.
- `modules/*`는 Kafka, HTTP, Spring MVC와 같은 외부 전달 기술을 직접 알지 않는다.
- `platform/*`는 모듈이 정의한 포트를 구현한다.
- Company는 다른 도메인 모듈에 의존하지 않는다.
- Scheduling은 Company의 출처 조회 API와 Outbox 기록 API에 의존한다.
- Collection은 Company의 출처 정보와 Outbox 기록 API에 의존한다.
- Posting은 Collection의 staging 조회 API와 Outbox 기록 API에 의존한다.
- Outbox는 다른 도메인 모듈을 참조하지 않는다.

Gradle 프로젝트 의존성과 ArchUnit 테스트로 위 규칙을 강제한다. Spring Modulith 검증은 각 실행 앱이 조립한 논리 모듈에 순환 의존성이 없는지 추가로 확인한다.

## 5. 컴포넌트 책임

### 5.1 API Server

첫 범위에서는 운영 및 검증에 필요한 최소 관리자 API만 제공한다.

- 출처 생성과 조회
- 수동 수집 요청
- CrawlRun 조회
- canonical 공고와 출처 상태 조회
- Actuator health

수동 수집은 Scheduler와 별도 흐름을 만들지 않고 같은 `CrawlRequestService`를 호출한다.

### 5.2 Scheduler Worker

- `enabled = true`이고 `next_crawl_at <= now`인 출처를 조회한다.
- 만료 가능한 MySQL lease와 `FOR UPDATE SKIP LOCKED`로 출처를 선점한다.
- `last_scheduled_generation`을 증가시킨다.
- CrawlRun과 `crawl.requested.v1` Outbox를 동일 트랜잭션에 저장한다.
- 첫 범위의 주기는 고정 기본 주기와 jitter만 사용한다. 점수 기반 동적 주기는 후속 확장이다.

### 5.3 Collector Worker

- `crawl.requested.v1`을 소비한다.
- CrawlRun을 조건부로 `REQUESTED → COLLECTING` 전환하고, 이미 완료된 Run은 외부 호출 없이 종료한다.
- Fixture 어댑터를 호출해 공통 `CollectedPosting`으로 변환한다.
- 같은 `crawl_run_id + source_item_key`를 조건부 upsert한다.
- `processed_events(collector-worker, event_id)` 기록, CrawlRun 완료, staging 저장, `crawl.completed.v1` Outbox를 한 최종화 트랜잭션에 저장한다.
- 실패 시 기존 공고 상태를 변경하지 않고 CrawlRun만 실패 상태로 전환한다.

외부 HTTP 또는 Fixture 읽기는 DB 트랜잭션 밖에서 수행한다. 동일 이벤트의 동시 소비로 외부 호출이 반복될 수는 있지만 최종화 트랜잭션의 상태 조건과 고유 제약으로 하나의 결과만 확정한다.

### 5.4 Processing Worker

- `crawl.completed.v1`의 `crawlRunId`로 staging을 조회한다.
- `crawlGeneration <= last_applied_generation`이면 STALE 결과로 끝내고 공고를 변경하지 않는다.
- staging을 제한된 페이지 크기로 처리한다.
- `sourceItemKey`, `identityFingerprint`, `contentHash`를 분리한다.
- 출처별 공고와 canonical 공고를 생성 또는 갱신한다.
- 전체 수집 성공에서만 관찰되지 않은 출처 공고의 missing 상태를 증가시킨다.
- 공고 변경과 `posting.*.v1` Outbox를 같은 페이지 트랜잭션에 저장한다.
- 최종화 트랜잭션에서 `last_applied_generation`과 CrawlRun 상태를 함께 갱신한다.

### 5.5 Outbox Relay

- `available_at <= now`인 Outbox 행을 lease로 선점한다.
- Kafka 발행 성공 후 `PUBLISHED`로 전환한다.
- 발행 이후 DB 상태 변경 전에 종료되면 같은 이벤트가 다시 발행될 수 있다.
- 중복은 정상 동작이며 소비자의 `processed_events`와 aggregate version이 흡수한다.

## 6. 데이터 흐름

```text
JobSource
  ↓ Scheduler 또는 수동 요청
CrawlRun(REQUESTED) + crawl.requested Outbox
  ↓ Outbox Relay / Kafka
Collector
  ↓
collected_posting_staging + CrawlRun(COLLECTED_FULL)
  + crawl.completed Outbox
  ↓ Outbox Relay / Kafka
Processor
  ↓
JobPostingSource + JobPosting + posting.created Outbox
```

Kafka 이벤트에는 `eventId`, `eventType`, `eventVersion`, `occurredAt`, `correlationId`, `aggregateId`, `aggregateVersion`, `payload`를 포함한다. `crawl.completed.v1`에는 staging 항목을 넣지 않고 `crawlRunId`, `jobSourceId`, `crawlGeneration`, `result`, `itemCount`, `adapterVersion`만 포함한다.

## 7. 최소 데이터 모델

### 7.1 테이블

- `companies`
- `job_sources`
- `crawl_runs`
- `collected_posting_staging`
- `job_postings`
- `job_posting_sources`
- `crawl_observations`
- `job_posting_snapshots`
- `outbox_events`
- `processed_events`

### 7.2 필수 제약

```text
companies
  UNIQUE(normalized_name)

job_sources
  UNIQUE(source_type, external_company_key)
  INDEX(enabled, next_crawl_at)
  INDEX(lease_until)

crawl_runs
  UNIQUE(job_source_id, generation)
  INDEX(status, updated_at)

collected_posting_staging
  UNIQUE(crawl_run_id, source_item_key)
  INDEX(crawl_run_id, id)

job_posting_sources
  UNIQUE(job_source_id, source_item_key)
  INDEX(job_source_id, status, last_seen_generation)

outbox_events
  UNIQUE(aggregate_type, aggregate_id, aggregate_version, event_type)
  INDEX(status, available_at)
  INDEX(claim_until)

processed_events
  UNIQUE(consumer_name, event_id)
```

## 8. 상태와 불변식

### 8.1 CrawlRun

```text
REQUESTED → COLLECTING ─┬→ COLLECTED_FULL → PROCESSING → PROCESSED
                       └→ FAILED
```

첫 범위의 Fixture 어댑터는 전량 성공 또는 실패만 반환한다. `COLLECTED_PARTIAL`의 모델과 마이그레이션은 포함하되 실제 부분 성공 어댑터는 다음 주기에 추가한다.

### 8.2 JobPostingSource

```text
ACTIVE → MISSING_1 → MISSING_2 → CLOSED
  ▲                              │
  └──────── 재관찰 ──────────────┘
```

### 8.3 JobPosting

```text
최초 생성 → OPEN       : posting.created.v1
OPEN 내용 변경 → OPEN  : posting.updated.v1
OPEN → CLOSED          : posting.closed.v1
CLOSED → OPEN          : posting.reopened.v1
```

canonical 공고는 연결된 유효 출처 중 하나라도 ACTIVE이면 OPEN이다.

## 9. 트랜잭션과 멱등성

- Scheduler 선점, generation 증가, CrawlRun 생성, Outbox 저장은 한 트랜잭션이다.
- Collector 외부 호출은 트랜잭션 밖에서 수행하고, 소비 기록, staging 저장, CrawlRun 완료, Outbox 저장은 한 최종화 트랜잭션이다.
- Processor의 소비 인계는 CrawlRun을 PROCESSING으로 전환하는 짧은 트랜잭션이다.
- Processor 페이지 단위의 staging 처리 표시, 출처/canonical 공고 변경, 공고 Outbox 저장은 한 트랜잭션이다.
- Processor 최종화는 최신 generation 재검증, `last_applied_generation` 갱신, CrawlRun PROCESSED 전환을 한 트랜잭션으로 수행한다.
- 소비자의 고유 제약 충돌은 오류가 아니라 이미 처리된 이벤트의 no-op이다.
- DB 낙관적 버전과 상태 조건을 함께 사용해 허용되지 않은 역전이를 거부한다.

## 10. 오류 처리와 복구

- Collector의 일시 오류는 제한된 지수 백오프로 재시도한다.
- Fixture 파싱 오류는 CrawlRun을 FAILED로 만들며 기존 공고의 missing 상태를 변경하지 않는다.
- Outbox claim은 `claim_until` 이후 재선점할 수 있다.
- Kafka 발행 후 DB 기록 전 장애는 중복 발행으로 복구한다.
- Processor가 페이지 중간에 종료되면 staging 처리 상태와 cursor로 재개한다.
- 더 높은 generation이 먼저 적용되면 낮은 generation은 STALE no-op으로 종료한다.
- 알 수 없는 예외는 구조화 로그에 correlation ID와 오류 분류를 기록하되 staging 원문이나 비밀값은 남기지 않는다.

## 11. 관측성

- 각 애플리케이션은 `/actuator/health`를 제공한다.
- 로그에는 `eventId`, `correlationId`, `crawlRunId`, `jobSourceId`, `generation`을 구조화 필드로 기록한다.
- 최소 지표는 Scheduler lease 수, CrawlRun 성공/실패, staging 항목 수, stale generation 수, 생성/변경/종료/재오픈 수, Outbox 대기 수와 발행 지연, Kafka consumer lag이다.

## 12. 테스트 설계

### 12.1 단위 테스트

- source item key와 두 해시의 안정성
- 내용만 변경될 때 identity fingerprint 유지
- FULL/FAILED/STALE별 missing 전이
- canonical OPEN/CLOSED/재오픈 계산
- 허용된 상태 전이와 거부된 역전이

### 12.2 아키텍처 테스트

- 모듈 순환 의존성 없음
- 다른 모듈의 `internal` 패키지 접근 금지
- 도메인 모듈에서 Spring MVC와 Kafka 구현 패키지 접근 금지
- 실행 애플리케이션 외부에 `@SpringBootApplication` 금지

### 12.3 통합 테스트

- 동시 Scheduler가 한 출처를 한 번만 선점
- 같은 `crawl.requested` 중복 전달 시 staging과 완료 Outbox 중복 없음
- 수집 항목은 MySQL에 저장되고 완료 이벤트 크기는 항목 수에 비례하지 않음
- Run 2가 Run 1보다 먼저 완료될 때 Run 1은 STALE
- 같은 Fixture를 반복 처리해 canonical 공고 중복 없음
- 연속 전체 수집에서 누락된 공고가 MISSING_1, MISSING_2, CLOSED로 전이
- CLOSED 공고 재관찰 시 OPEN과 `posting.reopened.v1`
- Outbox claim 만료와 중복 Kafka 발행 복구

## 13. 완료 조건

다음 조건을 모두 만족해야 이 구현 주기가 완료된다.

1. `./gradlew clean test`가 Java 21 toolchain으로 통과한다.
2. Docker Compose로 MySQL과 Kafka가 health 상태가 된다.
3. 다섯 실행 애플리케이션이 구성 오류 없이 기동한다.
4. 관리자 API 또는 테스트 harness에서 하나의 Fixture 출처를 등록하고 수집을 요청할 수 있다.
5. 수집 결과가 staging을 거쳐 canonical 공고로 저장된다.
6. Kafka 완료 이벤트에는 수집 항목이 아닌 `crawlRunId` 참조만 존재한다.
7. 중복 이벤트, 역순 generation, 종료, 재오픈 시나리오가 자동 테스트로 증명된다.
8. MySQL 상태 변경과 대응 Outbox 생성의 원자성이 장애 주입 테스트로 증명된다.
9. README에 로컬 실행, 테스트, 상태 확인 절차가 기록된다.

## 14. 후속 연결

이 기반 완료 후에는 다음 순서로 전체 MVP를 확장한다.

1. Identity와 관심 조건
2. Notification Inbox와 Discord/Email Sender
3. 실제 공식 기업 어댑터 3곳 이상
4. Elasticsearch 검색과 버전 기반 색인
5. Redis 캐시·rate limit과 장애 정책
6. 기본 통계, DLQ 운영 API, 관측 대시보드
7. 성능 실험과 AI 이력서 분석

각 후속 단계에서도 MySQL 원본, 최소 한 번 전달, 소비자 멱등성, 단조 증가 버전, 출처 상태와 canonical 상태 분리라는 상위 설계의 불변식을 유지한다.
