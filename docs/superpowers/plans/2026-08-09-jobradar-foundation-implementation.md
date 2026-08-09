# JobRadar 기반 및 최소 수직 파이프라인 구현 계획

- 작성일: 2026-08-09
- 설계: `docs/superpowers/specs/2026-08-09-jobradar-foundation-design.md`
- 상위 목표: `2026-08-08-jobradar-design.md`의 전체 JobRadar 완성
- 구현 방식: 작은 단위의 실패 테스트 → 최소 구현 → 전체 회귀 검증 → 의미 있는 커밋

## 1. 공통 구현 규칙

- 모든 Java 코드는 Java 21 toolchain으로 컴파일한다.
- 의존성 버전은 Spring Boot BOM과 Spring Modulith BOM에 맡기고 임의의 Spring Data 버전을 선언하지 않는다.
- 도메인 모듈은 웹·Kafka 구현 클래스에 의존하지 않는다.
- DB와 Kafka를 사용하는 검증은 Testcontainers를 사용하며 H2로 대체하지 않는다.
- MySQL 변경과 Outbox 저장은 같은 `@Transactional` 경계 안에서 수행한다.
- 외부 호출은 DB 트랜잭션 안에서 수행하지 않는다.
- 각 단계가 끝날 때 해당 모듈 테스트와 `./gradlew test`를 모두 실행한다.

## 2. 작업 1 — 빌드와 저장소 기반

### 생성 파일

- `settings.gradle.kts`
- `build.gradle.kts`
- `gradle.properties`
- `build-logic/settings.gradle.kts`
- `build-logic/build.gradle.kts`
- `build-logic/src/main/kotlin/jobradar.java-conventions.gradle.kts`
- `build-logic/src/main/kotlin/jobradar.spring-boot-application.gradle.kts`
- 각 서브프로젝트의 `build.gradle.kts`
- `.gitignore`, `.editorconfig`
- Gradle Wrapper 9.6.1

### 구현

1. 설계에 명시된 applications, modules, platform, tests 프로젝트를 `settings.gradle.kts`에 등록한다.
2. Java convention은 toolchain 21, UTF-8, JUnit Platform, 경고 출력, AssertJ/JUnit 공통 의존성을 설정한다.
3. Spring Boot application convention은 Boot 플러그인과 Actuator 기본 의존성을 적용한다.
4. 루트 `check`가 모든 서브프로젝트 테스트를 실행하도록 구성한다.

### 검증

- `./gradlew projects`
- `./gradlew test`
- `./gradlew javaToolchains`

## 3. 작업 2 — 로컬 인프라와 CI

### 생성 파일

- `compose.yaml`
- `.env.example`
- `.github/workflows/ci.yml`
- `README.md`

### 구현

1. `mysql:8.4.10`과 `apache/kafka:4.3.1`을 고정한다.
2. MySQL과 Kafka healthcheck를 정의한다.
3. 비밀값은 개발 전용 기본값과 환경 변수로 분리하고 실제 `.env`는 추적하지 않는다.
4. CI는 JDK 21에서 Wrapper 검증, `clean test`, 아키텍처 테스트를 실행한다.
5. README에 기동, 종료, 테스트, 로그 확인 명령을 기록한다.

### 검증

- `docker compose config`
- `docker compose up -d --wait mysql kafka`
- `docker compose ps`

## 4. 작업 3 — 공통 이벤트와 Outbox 도메인

### 대상

- `modules/outbox`
- `platform/mysql`

### 먼저 작성할 테스트

- 이벤트 envelope 필수 필드 검증
- aggregate version이 1 미만이면 거부
- Outbox 상태 전이 `PENDING → CLAIMED → PUBLISHED`
- 만료된 claim만 재선점 가능
- 같은 aggregate/version/type 중복 저장 거부

### 구현

1. `EventEnvelope`, `OutboxMessage`, `OutboxStatus`, `OutboxRepository` 포트를 정의한다.
2. event ID는 UUID, 시간은 주입된 `Clock`으로 생성한다.
3. MySQL persistence adapter와 Flyway `V1__foundation.sql`의 Outbox/processed event 테이블을 구현한다.
4. payload는 JSON으로 저장하되 이벤트 메타데이터 컬럼을 별도로 둔다.

### 검증

- `./gradlew :modules:outbox:test`
- MySQL Testcontainer 고유 제약 통합 테스트

## 5. 작업 4 — Company와 JobSource

### 대상

- `modules/company`
- `platform/mysql`
- `applications/api-server`

### 먼저 작성할 테스트

- 기업 이름 정규화와 중복 방지
- 출처 생성 시 필수 키와 수집 주기 검증
- 비활성 출처는 due 조회에서 제외
- 출처 생성/조회 API 유효성 및 표준 오류 응답

### 구현

1. `Company`, `JobSource`, `SourceType`, repository 포트를 정의한다.
2. MySQL adapter와 Flyway 테이블·인덱스를 구현한다.
3. 관리자용 기업/출처 생성 및 조회 API를 구현한다.
4. API Entity 직접 노출을 금지하고 request/response DTO를 사용한다.

### 검증

- 모듈 단위 테스트
- MySQL repository 통합 테스트
- MockMvc API 테스트

## 6. 작업 5 — Scheduler와 CrawlRun

### 대상

- `modules/scheduling`
- `platform/mysql`
- `applications/scheduler-worker`
- `applications/api-server`

### 먼저 작성할 테스트

- 허용된 CrawlRun 상태 전이
- 동일 출처 generation 단조 증가
- 두 Scheduler의 동시 선점에서 한 Run만 생성
- 수동 요청과 자동 Scheduler가 같은 서비스를 사용
- Run 생성과 Outbox 저장 중 하나가 실패하면 전체 롤백

### 구현

1. `CrawlRun`, `CrawlRunStatus`, `CrawlRequestService`를 구현한다.
2. MySQL `FOR UPDATE SKIP LOCKED`와 lease 만료 조건으로 due 출처를 선점한다.
3. generation 증가, next crawl 계산, CrawlRun, `crawl.requested.v1` Outbox를 하나의 트랜잭션으로 묶는다.
4. Scheduler 실행 주기와 batch size를 configuration property로 노출한다.
5. 수동 수집 API는 같은 서비스를 호출한다.

### 검증

- 동시성 Testcontainer 테스트
- rollback 장애 주입 테스트
- Scheduler application context 기동 테스트

## 7. 작업 6 — Collection 계약과 Fixture Adapter

### 대상

- `modules/collection`
- `adapters/source-fixture` 프로젝트 추가
- `platform/mysql`

### 먼저 작성할 테스트

- 필수 수집 필드 검증
- 제목/본문 변경에도 source item key 안정성 유지
- 중복 source item key 제거
- 정상·빈 결과·잘못된 Fixture 오류 분류

### 구현

1. `JobSourceAdapter`, `CollectionRequest`, `CollectionResult`, `CollectedPosting` 계약을 만든다.
2. classpath JSON Fixture를 읽는 어댑터를 구현한다.
3. Fixture 버전과 결과 메타데이터를 반환한다.
4. 실제 HTTP 어댑터와 같은 timeout/error 분류 포트를 유지한다.

### 검증

- Fixture 계약 테스트
- 데이터 변경 전후 source item key 회귀 테스트

## 8. 작업 7 — Collector Worker와 Staging

### 대상

- `modules/collection`
- `modules/scheduling`
- `platform/mysql`
- `platform/kafka`
- `applications/collector-worker`

### 먼저 작성할 테스트

- 같은 `crawl.requested.v1` 중복 소비 시 한 결과만 확정
- 수집 항목 수가 늘어도 `crawl.completed.v1` payload 크기는 일정 범위
- staging 고유 제약과 batch 저장
- 실패 수집이 기존 공고 상태에 영향 없음

### 구현

1. 조건부로 CrawlRun을 COLLECTING으로 전환한다.
2. DB 트랜잭션 밖에서 어댑터를 호출한다.
3. 결과 최종화 트랜잭션에서 staging, processed event, CrawlRun, 완료 Outbox를 저장한다.
4. Kafka listener는 event ID와 correlation ID를 로깅 컨텍스트로 전파한다.

### 검증

- MySQL/Kafka Testcontainer 중복 전달 테스트
- 1개와 10,000개 항목의 완료 이벤트 직렬화 크기 비교

## 9. 작업 8 — Posting 도메인과 해시

### 대상

- `modules/posting`

### 먼저 작성할 테스트

- canonical URL 추적 파라미터 제거
- identity fingerprint와 content hash 변경 독립성
- 신규·변경 판정
- source missing 및 재관찰 상태 전이
- 여러 출처 중 하나가 ACTIVE이면 canonical OPEN

### 구현

1. 정규화된 공고 값 객체를 만든다.
2. SHA-256 기반 identity/content 해시 서비스를 구현한다.
3. `JobPosting`, `JobPostingSource`, 상태 전이와 posting version 증가 규칙을 구현한다.
4. 유사도 병합은 하지 않고 정확한 source key 연결만 구현한다.

### 검증

- 순수 단위 테스트 전체 통과
- 상태 전이 property-style parameterized test

## 10. 작업 9 — Processing Worker

### 대상

- `modules/posting`
- `modules/collection`
- `modules/scheduling`
- `platform/mysql`
- `platform/kafka`
- `applications/processing-worker`

### 먼저 작성할 테스트

- 최신 generation의 staging만 적용
- 높은 generation 이후 낮은 generation은 STALE no-op
- 페이지 재처리 시 posting version 중복 증가 없음
- FULL 성공에서만 missing 증가
- 신규·변경·종료·재오픈 이벤트의 단조 version
- 도메인 변경 실패 시 Outbox도 롤백

### 구현

1. 완료 이벤트 intake 트랜잭션에서 `processed_events`와 PROCESSING 인계를 저장한다.
2. staging을 ID cursor 기반 bounded page로 읽는다.
3. 페이지 트랜잭션에서 source/canonical 공고, observation, snapshot, Outbox를 저장한다.
4. 최종화 시 generation을 재검증하고 `last_applied_generation`과 PROCESSED 상태를 갱신한다.
5. PROCESSING 상태 Run 재개 스케줄러를 추가한다.

### 검증

- 역순·중복·중단 후 재개 MySQL 통합 테스트
- 모든 공고 상태 이벤트 payload 계약 테스트

## 11. 작업 10 — Kafka Outbox Relay

### 대상

- `modules/outbox`
- `platform/mysql`
- `platform/kafka`
- `applications/outbox-relay`

### 먼저 작성할 테스트

- 여러 Relay가 같은 Outbox 행을 동시에 발행하지 않음
- claim 만료 후 재선점
- 발행 실패 시 RETRY_WAIT과 지수 백오프
- 발행 성공 후 DB 표시 전 장애에서 중복 발행 허용

### 구현

1. MySQL lease 기반 batch claim을 구현한다.
2. event type을 Kafka topic으로 매핑하고 aggregate ID를 key로 사용한다.
3. producer acknowledgement 뒤 PUBLISHED로 전환한다.
4. 재시도 횟수, available time, last error를 기록한다.

### 검증

- MySQL/Kafka Testcontainer relay 통합 테스트
- 중복 발행 후 Collector/Processor 최종 상태 불변 테스트

## 12. 작업 11 — API, 관측성, E2E

### 구현

1. CrawlRun, staging count, 공고, 출처 상태 조회 API를 완성한다.
2. 공통 오류 응답과 request correlation ID filter를 추가한다.
3. health, Prometheus 지표, 구조화 로그를 설정한다.
4. Compose에 다섯 애플리케이션 profile을 추가한다.
5. Fixture 출처 등록부터 canonical 공고 저장까지 E2E 테스트를 만든다.

### 검증

- 모든 application context test
- `./gradlew clean test`
- `docker compose up -d --build --wait`
- API를 통한 Fixture 수집 E2E
- 재실행 후 중복 없음 확인

## 13. 작업 12 — 기반 주기 완료 감사

1. 설계 문서 13절의 완료 조건을 항목별로 증거와 연결한다.
2. 테스트 이름이 실제 불변식을 검증하는지 구현을 읽어 확인한다.
3. `git diff --check`, 전체 테스트, Compose health, API E2E를 다시 실행한다.
4. README에 검증 결과와 제한 사항을 기록한다.
5. 기반 주기를 커밋한 뒤 상위 설계의 다음 기능 주기 계획을 작성한다.

## 14. 전체 프로젝트 후속 주기

기반 주기 이후에도 목표는 축소하지 않고 다음 순서로 계속한다.

1. Identity, 이메일 인증, JWT/Refresh Token family
2. 관심 조건과 알림함 exactly-once
3. Discord/Email 발송 상태와 UNKNOWN 처리
4. 공식 기업 API/RSS/HTML 어댑터 3곳 이상
5. Elasticsearch 검색, postingVersion, 재색인 alias 전환
6. Redis 캐시와 rate limit 장애 정책
7. 기술·기업·지역·연차 통계와 운영 API
8. DLQ, Grafana/Prometheus/OpenTelemetry, 장애 주입
9. 100만 건 성능 실험과 보고서
10. AI 이력서 분석과 서비스 분리 실험

전체 완료 선언은 `2026-08-08-jobradar-design.md` 17절의 모든 최종 인수 조건을 현재 실행 증거로 검증한 뒤에만 한다.
