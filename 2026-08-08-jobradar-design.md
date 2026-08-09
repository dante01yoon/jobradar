# JobRadar 백엔드 시스템 설계

- 문서 상태: P0/P1 검토 반영 설계안
- 최초 작성일: 2026-08-08
- 최종 수정일: 2026-08-09
- 목표: 백엔드 핵심 기술을 학습하면서 실제 배포 가능한 채용공고 탐지 서비스를 단계적으로 완성한다.

## 1. 제품 개요

JobRadar는 사용자가 관심 기업을 등록하면 기업 공식 채용 페이지를 주기적으로 수집하여 신규·변경·종료 공고를 탐지하고 이메일 또는 Discord로 알리는 서비스다. 수집된 데이터를 이용해 기술 스택, 요구 경력, 기업 및 지역별 채용 추세를 분석하며, 후속 단계에서는 사용자의 경력기술서와 채용공고를 비교해 개선점을 제안한다.

### 1.1 MVP 성공 기준

1. 사용자가 이메일 인증을 거쳐 가입하고 로그인할 수 있다.
2. 사용자가 관심 기업·직무·기술 스택과 알림 채널·발송 주기를 등록할 수 있다.
3. 기업 공식 채용 페이지 3~5곳을 실제로 수집한다.
4. 사람인·원티드·잡코리아는 동일한 인터페이스를 사용하는 모의 어댑터로 제공한다.
5. 신규 공고와 종료 공고를 탐지한다.
6. 신규·종료·재오픈 이벤트를 내부 알림함에 정확히 한 번 저장하고, 이메일과 Discord는 공급자 기능 범위 안에서 중복을 최소화해 발송한다.
7. 키워드, 기술 스택, 지역, 경력 조건으로 공고를 검색한다.
8. 기술 스택 Top 10과 기업·지역·연차별 기본 통계를 제공한다.
9. 장애, 재시도, 처리 지연, 캐시 적중률을 관측할 수 있다.

### 1.2 MVP 제외 범위

- 외부 채용 플랫폼을 허가 없이 직접 크롤링하지 않는다.
- 모바일 앱과 복잡한 관리자 UI는 만들지 않는다.
- AI 이력서 분석은 핵심 수집 파이프라인이 안정화된 뒤 추가한다.
- 처음부터 모든 기능을 독립 마이크로서비스로 분리하지 않는다.

## 2. 설계 원칙

- **완주 가능한 분산 구조:** 모듈러 모놀리스의 코드 관리 이점과 독립 워커의 장애 격리 이점을 함께 사용한다.
- **MySQL이 원본:** Redis와 Elasticsearch는 언제든 재구축할 수 있는 파생 저장소다.
- **최소 한 번 전달을 전제로 설계:** Kafka 메시지는 중복될 수 있으므로 모든 소비자는 멱등해야 한다.
- **DB 저장과 이벤트 발행의 원자성:** Transactional Outbox 패턴을 사용한다.
- **작은 참조 이벤트:** 대량 수집 결과는 MySQL staging에 저장하고 Kafka에는 `crawlRunId`와 메타데이터만 전달한다.
- **단조 증가 버전:** 출처 수집은 `crawlGeneration`, canonical 공고는 `postingVersion`으로 오래되거나 순서가 뒤집힌 이벤트를 거부한다.
- **출처 상태에서 canonical 상태 계산:** 개별 출처 공고의 상태를 먼저 변경하고 연결된 출처가 모두 종료된 경우에만 canonical 공고를 종료한다.
- **수집 출처 격리:** 사이트별 구현을 어댑터 뒤에 숨겨 변경과 장애가 핵심 도메인으로 전파되지 않게 한다.
- **측정 후 최적화:** 인덱스, 캐시, 파티션 수는 부하 테스트와 실행 계획을 근거로 결정한다.
- **개인정보 최소화:** 이력서 원문과 분석 데이터는 채용공고 데이터와 분리하고 접근 권한과 보존 정책을 둔다.

## 3. 기술 스택

| 영역 | 선택 | 학습 목적 |
|---|---|---|
| 언어 | Java 21 | 레코드와 현대 Java 기반 서버 개발, Collector 외부 I/O의 선택적 가상 스레드 활용 |
| 애플리케이션 | Spring Boot 4.1.x, Spring Modulith | 모듈 경계, 트랜잭션, 보안, 운영 기능 |
| 빌드 | Gradle 멀티프로젝트 | 실행 앱과 도메인 모듈 분리 |
| 원본 DB | MySQL 8.4 | 정규화, 트랜잭션, 복합 인덱스, 실행 계획 |
| ORM | Spring Data JPA | Aggregate 저장, 변경 감지, 트랜잭션 경계 |
| 동적 쿼리 | QueryDSL | 타입 안전한 조건 검색, 통계, 운영 조회 |
| 메시징 | Kafka | 이벤트 기반 처리, 파티셔닝, 재시도, DLQ |
| 캐시 | Redis | 캐싱, 분산 락, 호출 제한, 짧은 중복 방지 |
| 검색 | Elasticsearch + Spring Data Elasticsearch | 역색인, 필터, 집계, 색인 동기화 |
| 객체 저장소 | MinIO 로컬 / S3 배포 | 이력서 원문과 대용량 파일 보관 |
| 수집 | HTTP Client, Jackson XML, Jsoup + 필요 시 Playwright 별도 런너 | 공식 API·RSS·HTML 수집과 동적 페이지 격리 |
| 관측성 | Micrometer, Prometheus, Grafana, OpenTelemetry | 지표, 로그 상관관계, 분산 추적 |
| 테스트 | JUnit 5, Testcontainers, WireMock, ArchUnit | 실제 인프라 통합 테스트와 경계 검증 |
| 부하 테스트 | k6 또는 Gatling | 처리량, 지연 시간, 병목 측정 |
| 로컬 실행 | Docker Compose | 동일한 개발·검증 환경 제공 |

구현 시작 시 Spring Boot `4.1.x`의 안정 패치 버전을 고정하고, 개별 Spring Data 버전을 임의로 조합하지 않고 Spring Boot BOM이 관리하는 조합을 사용한다. Elasticsearch 버전은 해당 BOM의 Spring Data Elasticsearch 릴리스와 공식 호환표를 기준으로 고정한다. 로컬에서는 단일 노드로 실행하고, 운영에서는 데이터량과 가용성 요구를 측정한 뒤 노드 수와 샤드 수를 결정한다.

Java 21 가상 스레드는 Collector의 외부 HTTP I/O처럼 대기 시간이 긴 작업에 우선 적용한다. JPA 처리량은 가상 스레드 수가 아니라 MySQL 커넥션 풀, 락, 트랜잭션 크기에 의해 제한되므로 별도의 bounded executor와 커넥션 풀 지표로 제어한다.

## 4. 저장소와 실행 애플리케이션 구조

```text
jobradar/
├── applications/
│   ├── api-server/
│   ├── scheduler-worker/
│   ├── collector-worker/
│   ├── processing-worker/
│   ├── search-indexer/
│   ├── notification-worker/
│   ├── analytics-worker/
│   ├── resume-guide-worker/
│   └── outbox-relay/
├── modules/
│   ├── identity/
│   ├── company/
│   ├── subscription/
│   ├── scheduling/
│   ├── collection/
│   ├── posting/
│   ├── search/
│   ├── notification/
│   ├── analytics/
│   └── resume-analysis/
├── adapters/
│   ├── source-company-a/
│   ├── source-company-b/
│   ├── source-company-c/
│   ├── source-saramin-fixture/
│   ├── source-wanted-fixture/
│   └── source-jobkorea-fixture/
├── platform/
│   ├── mysql/
│   ├── kafka/
│   ├── redis/
│   ├── elasticsearch/
│   └── observability/
└── tests/
    ├── architecture/
    ├── integration/
    ├── end-to-end/
    └── performance/
```

모든 실행 앱은 같은 도메인 모듈을 재사용하지만 서로 다른 프로세스로 실행한다. 모듈 간 호출은 공개된 애플리케이션 서비스와 이벤트 계약을 통해서만 허용하고 ArchUnit 또는 Spring Modulith 검증으로 순환 의존성을 차단한다. `resume-guide-worker`는 AI 단계에서 활성화한다.

### 4.1 API Server

API Server는 사용자 요청과 동기 조회를 처리하는 진입점이다.

- 회원가입, 로그인, 로그아웃, 토큰 갱신
- 이메일 인증과 인증 메일 재발송
- 관심 기업·직무·기술 스택 등록
- 이메일·Discord 알림 채널과 발송 주기 설정
- 채용공고 목록·상세 조회
- 사용자 알림함 조회와 읽음 처리
- 이력서 업로드·조회·삭제
- 기업·수집 출처·DLQ·재색인을 관리하는 관리자 API

조회 데이터의 기준은 목적에 따라 분리한다.

| 조회 대상 | 기준 저장소 | Redis 역할 |
|---|---|---|
| 회원, 관심 조건, 알림 설정·알림함 | MySQL | 자주 읽는 일부 결과만 Cache Aside |
| 채용공고 키워드·필터 검색 | Elasticsearch | 짧은 TTL의 인기 검색 결과 캐시 |
| 채용공고 상세 | MySQL | 공고 변경 이벤트로 무효화되는 상세 캐시 |
| 기술·기업·지역 통계 | 집계 테이블 또는 Elasticsearch Aggregation | 계산된 결과 캐시 |

API Server는 크롤링, 공고 동일성 판정, 외부 알림 발송을 요청 스레드에서 직접 수행하지 않는다.

### 4.2 Scheduler Worker

Scheduler는 수집 대상과 실행 시각만 결정한다. 실제 외부 호출은 Collector가 수행한다.

- `enabled = true AND next_crawl_at <= now`인 출처를 실행 대상으로 조회한다.
- 최근 14일 신규 공고 빈도와 관심 사용자 수를 0~1로 정규화한다.
- 기본 점수는 `0.6 × 공고 빈도 점수 + 0.4 × 관심 사용자 점수`로 계산한다.
- 관심 사용자 수는 대형 기업 쏠림을 줄이기 위해 로그 스케일로 정규화한다.

| 우선순위 | 점수 | 기본 수집 주기 |
|---|---:|---:|
| HIGH | 0.70 이상 | 30분 |
| MEDIUM | 0.30 이상 0.70 미만 | 1시간 |
| LOW | 0.30 미만 | 6시간 |

- 모든 주기에 ±10% jitter를 적용해 정각 요청 집중을 방지한다.
- 사이트별 최소 호출 간격과 일일 호출 한도를 우선 적용한다.
- 연속 실패 시 지수 백오프로 주기를 늘리고, 성공 시 기본 주기로 복귀한다.
- 여러 Scheduler 인스턴스는 MySQL의 만료 가능한 lease와 `FOR UPDATE SKIP LOCKED`를 사용해 같은 출처를 동시에 선점하지 않는다.
- 선점 트랜잭션에서 `last_scheduled_generation`을 1 증가시키고 `crawl_runs(job_source_id, generation)`을 생성한다.
- 출처별 한 generation은 하나의 `crawlRunId`만 가지며 `UNIQUE(job_source_id, generation)`으로 보장한다.
- 선점, generation 부여, `next_crawl_at` 갱신, CrawlRun 생성, `crawl.requested` Outbox 저장을 하나의 트랜잭션에서 처리한다.
- 관리자 수동 수집 API도 별도 이벤트 경로를 만들지 않고 동일한 `CrawlRequestService`를 호출한다.

### 4.3 Collector Worker(Crawler)

Collector는 `crawl.requested`를 소비해 외부 출처에서 데이터를 가져오고 공통 수집 형식으로 변환한다. 수집 방식의 우선순위는 다음과 같다.

```text
공식 API → RSS → 정적 HTML → JavaScript 브라우저 수집
```

- 공식 API가 있으면 인증·호출 제한 정책을 준수해 API를 사용한다.
- RSS가 있으면 XML을 파싱하고 원문 링크를 보존한다.
- HTML은 Jsoup으로 처리하고 동적 렌더링이 꼭 필요한 출처만 별도 Playwright 런너로 보낸다.
- 사이트별 timeout, rate limit, robots.txt, 이용약관 검토 결과를 적용한다.
- 요청의 `crawlRunId`와 `crawlGeneration`을 처리 키로 사용한다. 같은 요청이 다시 전달되어 HTTP 호출이 반복될 수는 있지만 결과는 같은 CrawlRun에 멱등하게 기록한다.
- 수집 결과는 Kafka payload에 넣지 않는다. 출처 ID, 외부 공고 ID 또는 안정적인 `sourceItemKey`, URL, 제목, 본문, 위치, 경력, 게시·마감 시각을 `collected_posting_staging`에 저장한다.
- `crawl_runs` 완료 상태 변경, staging 저장, `crawl.completed` Outbox 저장을 하나의 MySQL 트랜잭션으로 처리한다.
- 수천 건의 staging 저장은 JDBC batch를 사용하되 트랜잭션이 완료되기 전에는 완료 이벤트를 노출하지 않는다.
- `crawl.completed`에는 `crawlRunId`, `jobSourceId`, `crawlGeneration`, 결과 상태, 항목 수, 어댑터 버전만 담는다.
- 원문 HTML처럼 큰 자료는 장애 분석에 필요한 경우에만 MinIO/S3에 제한된 보존 기간으로 저장하고 staging에는 객체 참조를 둔다.
- Collector는 `JobPosting`을 직접 생성하거나 신규·변경·종료를 판단하지 않는다.
- 전체 수집 성공, 부분 성공, 실패를 구분해 `crawl.completed` 또는 `crawl.failed`를 발행한다.

```json
{
  "eventId": "01J...",
  "eventType": "crawl.completed",
  "crawlRunId": 12345,
  "jobSourceId": 17,
  "crawlGeneration": 812,
  "result": "FULL_SUCCESS",
  "itemCount": 327,
  "adapterVersion": "company-a:1.3.0"
}
```

### 4.4 Processing Worker(Job Processor)

Job Processor는 수집 데이터를 도메인 데이터로 바꾸는 유일한 컴포넌트다.

- 추적 파라미터 제거와 canonical URL 생성
- 공고 제목·회사명·지역·경력 표기 정규화
- 안전한 HTML 제거와 본문 텍스트 추출
- 주요 업무·자격 요건·우대 사항·복리후생 섹션 분리
- 사전과 규칙 기반 기술 스택 추출
- 변경되지 않는 필드 기반 `identityFingerprint` 생성
- 변경 가능한 내용 기반 `contentHash` 생성
- 신규·변경·종료 상태 판정
- 동일 출처 및 여러 출처 사이의 중복 공고 병합

Processor는 `crawlRunId`로 staging 항목을 페이지 단위 조회하고 출처별 processing lease로 한 generation씩 적용한다. 처리 시작 전에 `crawlGeneration`을 `job_sources.last_applied_generation`과 비교한다.

- `crawlGeneration <= last_applied_generation`: 중복 또는 오래된 결과로 기록하고 공고 상태를 변경하지 않는다.
- `crawlGeneration > last_applied_generation`: staging을 bounded page 단위로 처리하고 완료 시 `last_applied_generation`을 원자적으로 갱신한다.
- 페이지 재처리는 staging 항목별 처리 키와 조건부 upsert로 멱등하게 만든다.
- 공고 이벤트에는 단조 증가하는 `postingVersion`을 포함한다.

대용량 배치를 하나의 거대 트랜잭션으로 처리하지 않는다.

1. Kafka intake 트랜잭션: `processed_events`를 삽입하고 CrawlRun을 `PROCESSING`으로 전환해 durable DB 작업으로 인계한다.
2. 페이지 트랜잭션: staging 처리 표시, source/canonical 변경, 해당 공고 Outbox를 한 트랜잭션으로 커밋한다.
3. 최종화 트랜잭션: 모든 페이지 완료 확인, missing·canonical 상태 계산, `last_applied_generation`과 CrawlRun `PROCESSED`를 함께 갱신한다.

프로세스가 중단되면 Kafka 이벤트를 다시 요구하지 않고 `PROCESSING` 상태와 staging cursor를 조회해 재개한다.

`identityFingerprint`와 `contentHash`는 다음처럼 분리한다.

```text
identityFingerprint
= company + normalizedTitle + region + employmentType + stableApplyTarget

contentHash
= description + skills + career + deadline + structuredSections
```

동일 공고 판단은 정확도가 높은 조건부터 적용한다.

1. 같은 출처의 외부 공고 ID가 동일하다.
2. 추적 파라미터를 제거한 지원 URL이 동일하다.
3. 기업·정규화 제목·근무 지역·고용 형태와 `identityFingerprint`가 동일하다.
4. 제목·본문 유사도가 높고 마감일·지역 등 보조 조건까지 일치한다.

유사도만 일치하는 경우에는 `posting_merge_candidates`에 후보로 기록한다. 사전에 정한 높은 임계값과 보조 조건을 모두 만족하거나 관리자가 승인한 `confirmed link`만 canonical 공고에 연결한다. 동일 공고로 확정되면 새로운 `job_postings` 행을 만들지 않고 `job_posting_sources`와 `crawl_observations`에 출처와 수집 이력을 추가한다.

종료와 재오픈은 출처 상태를 기준으로 계산한다.

- `FULL_SUCCESS`에서만 관찰되지 않은 `JobPostingSource`의 missing 단계를 증가시킨다.
- `PARTIAL_SUCCESS`, `FAILED`, 오래된 generation은 missing 단계를 변경하지 않는다.
- 명시적 종료도 먼저 해당 `JobPostingSource`에 적용한다.
- 연결된 유효 출처가 하나라도 `ACTIVE`이면 canonical `JobPosting`은 `OPEN`이다.
- 모든 유효 출처가 `CLOSED`일 때만 canonical 공고를 `CLOSED`로 변경한다.
- 종료된 출처 또는 canonical 공고가 다시 관찰되면 `ACTIVE`/`OPEN`으로 복구하고 `posting.reopened.v1`을 발행한다.

### 4.5 Kafka와 Outbox Relay

Kafka는 수집 파이프라인과 공고 상태 변경 이후의 후속 작업을 분리한다.

```text
posting.created
├── Notification Consumer
├── Search Index Consumer
├── Analytics Consumer
└── Resume Guide Consumer
```

- Collector와 Processor를 분리한다.
- 공고 저장과 검색 색인·알림·통계·AI 처리를 분리한다.
- AI 또는 외부 알림 장애가 공고 저장에 영향을 주지 않게 한다.
- Consumer 수를 늘려 독립적으로 처리량을 확장할 수 있게 한다.
- Kafka 자체를 원본 저장소로 사용하지 않으며, MySQL 상태 변경과 이벤트 생성은 Transactional Outbox로 묶는다.
- Outbox는 `status`, `available_at`, `claimed_by`, `claim_until`, `attempt_count`, `published_at`, `last_error`, `aggregate_id`, `aggregate_version`을 관리한다.
- Outbox Relay는 발행 가능한 행을 lease로 선점해 Kafka로 전달하고 성공한 이벤트를 발행 완료로 표시한다.
- Relay가 Kafka 발행 후 DB 표시 전에 종료되면 같은 이벤트가 다시 발행될 수 있으며 이는 정상적인 최소 한 번 전달로 취급한다.
- 같은 aggregate의 이벤트 순서는 Relay 실행 순서가 아니라 소비자가 `aggregateVersion`을 비교해 검증한다.

### 4.6 Notification Consumer와 Sender

Notification Consumer는 `posting.created`, `posting.closed`, `posting.reopened`를 받아 사용자 매칭과 알림 계획을 만든다.

```text
공고 이벤트 수신
→ 기업·직무·기술 스택·지역·경력 조건으로 사용자 조회
→ UserJobAlert 알림함 항목을 즉시 생성
→ 사용자별 발송 주기 확인
→ notification.requested 생성
→ Notification Sender가 Email 또는 Discord로 발송
```

- 알림함 저장과 외부 채널 발송은 분리한다.
- 지원 주기는 `즉시`, `1시간 묶음`, `하루 1회 요약`, `외부 발송 안 함`이다.
- 1시간·일일 요약은 아직 발송되지 않은 알림함 항목을 사용자·채널별로 묶는다.
- `사용자 + sourceEventId`로 내부 알림함 중복을 막고 `알림함 + 채널`로 외부 발송 중복을 최소화한다. 같은 공고의 CLOSED → REOPENED → CLOSED도 서로 다른 source event로 정상 기록한다.
- Notification Sender만 외부 이메일·Discord API를 호출한다.
- 내부 알림함은 DB 트랜잭션과 고유 제약으로 정확히 한 번 생성한다.
- 외부 발송은 `PENDING → CLAIMED → SENT`, `RETRY_WAIT`, `PERMANENT_FAILURE`, `UNKNOWN` 상태를 사용한다.
- 공급자가 멱등 키를 지원하면 같은 키로 재시도하고, provider message ID 조회가 가능하면 결과를 대조한다.
- 발송 성공 여부가 불명확하고 공급자 확인 기능도 없으면 `UNKNOWN`으로 전환해 자동 재발송하지 않고 운영 정책에 맡긴다.
- 제품 보장은 “내부 알림함 정확히 한 번, 외부 발송은 공급자 기능 범위 내 중복 최소화”로 제한한다.

## 5. 전체 아키텍처

```text
사용자
  │
  ▼
API Server ───────────────────────────────┐
  │                                      │
  ▼                                      ▼
MySQL (System of Record)              Redis Cache
  │
  ├── 회원 / 관심 조건 / 공고 / 알림함
  │
  ├── Scheduler Worker
  │      next_crawl_at + priority_score
  │              │
  └──────────────┴── Outbox Event
          │
          ▼
      Outbox Relay
          │
          ▼
Kafka: crawl.requested
          │
          ▼
   Collector Worker ──→ 외부 채용 페이지
          │
          ├──→ MySQL: crawl_runs + collected_posting_staging
          │                 + crawl.completed Outbox
          │
          ▼
Kafka: crawl.completed / crawl.failed (batch reference only)
          │
          ▼
   Processing Worker
   crawlRunId page 조회 → generation 검증
   → 정규화 → 출처 상태 → canonical 상태
          │
          ├──→ Kafka: posting.created/updated/closed/reopened
          │              │
          │              ├──→ Search Indexer → Elasticsearch
          │              ├──→ Notification Consumer → UserJobAlert
          │              │             ↓
          │              │      Notification Sender → Email/Discord
          │              └──→ Analytics Projection
          ▼
        MySQL
```

### 5.1 주요 데이터 흐름

1. 사용자가 관심 기업을 등록한다.
2. Scheduler가 출처를 lease로 선점하고 generation과 CrawlRun을 생성한 뒤 `crawl.requested`를 Outbox에 기록한다.
3. Outbox Relay가 이벤트를 Kafka로 발행한다.
4. Collector Worker가 결과를 `collected_posting_staging`에 저장하고 batch reference만 포함한 `crawl.completed` Outbox를 기록한다.
5. Processing Worker가 `crawlRunId`로 staging을 페이지 조회하고 낮거나 같은 generation을 상태 변경 없이 종료한다.
6. 새 generation은 identity fingerprint와 content hash를 분리해 신규·변경·병합 후보를 판단한다.
7. `FULL_SUCCESS`일 때만 출처별 missing 상태를 증가시키고, 모든 유효 출처가 닫힌 경우에만 canonical 공고를 종료한다.
8. 소비자 처리 기록, 공고 상태·`postingVersion` 변경, 후속 Outbox 이벤트를 같은 MySQL 트랜잭션으로 저장한다.
9. 검색, 알림, 분석, Resume Guide 소비자는 `postingVersion`이 낮은 이벤트를 무시하고 상태 변경 이벤트를 독립적으로 처리한다.

## 6. 핵심 모듈

### 6.1 Identity

- 이메일·비밀번호 회원가입 및 로그인
- 일회용 이메일 인증 토큰의 해시·만료 시각·사용 시각 관리
- 인증 메일 재발송 횟수 제한과 이메일 주소별 rate limit
- Argon2 또는 BCrypt 비밀번호 해시
- 짧은 수명의 Access Token과 family 단위로 회전하는 Refresh Token
- Refresh Token은 `Secure`, `HttpOnly`, 적절한 `SameSite` 쿠키로 전달하고 서버에는 해시만 저장
- 사용된 이전 Refresh Token의 재사용을 감지하면 해당 token family 전체를 폐기
- 쿠키 기반 refresh·logout 요청에 Origin 검증 또는 CSRF 토큰 적용
- 이메일 인증 토큰은 조건부 원자 갱신으로 한 번만 사용하고, 이메일 변경 시 기존 인증 상태와 토큰을 폐기
- 사용자 탈퇴 트랜잭션은 계정을 비활성화하고 개인정보 삭제 Outbox를 기록하며, 비동기 삭제 작업을 재시도·감사 가능하게 수행

### 6.2 Company와 Subscription

- 기업, 수집 출처, 수집 주기 관리
- 사용자별 관심 기업·직무·기술 스택·지역·경력 필터 관리
- 이메일과 Discord Webhook 채널 등록 및 활성화 검증
- Webhook 주소와 토큰성 데이터는 암호화하여 저장하고 API 응답에서 마스킹
- Discord Webhook은 HTTPS와 허용된 Discord hostname만 허용하고 redirect를 금지한다.
- DNS 해석 전후 사설·loopback·link-local IP를 차단하고 Notification Worker의 egress allowlist를 적용한다.
- Webhook 암호화 값에는 키 버전을 저장해 키 회전을 지원하며 URL·응답 본문의 비밀값을 로그에 남기지 않는다.

### 6.3 Collection

```java
public interface JobSourceAdapter {
    SourceType supports();
    CollectionResult collect(CollectionRequest request);
}
```

- 어댑터는 API, RSS, HTML, 브라우저 수집 방식을 같은 결과 계약으로 제공한다.
- 공식 API와 RSS를 HTML보다 우선하고 정적 HTML은 Jsoup 기반으로 처리한다.
- JavaScript 렌더링이 필요한 사이트만 별도 브라우저 런너로 보낸다.
- 사이트별 호출 제한, 타임아웃, User-Agent, robots.txt 및 이용약관 검토 결과를 설정으로 관리한다.
- 원본 HTML 전체를 무기한 저장하지 않는다. 장애 분석에 필요한 제한된 샘플만 만료 정책과 함께 저장한다.
- 실제 어댑터는 기업 공식 채용 페이지 3~5개로 제한한다.
- 외부 채용 플랫폼 어댑터는 고정 Fixture를 읽어 전체 파이프라인을 검증한다.
- 외부 ID가 없는 어댑터는 내용 변경에도 안정적인 `sourceItemKey`를 생성해야 하며 어댑터 계약 테스트로 안정성을 검증한다.

### 6.4 Posting과 변경 탐지

- 1차 식별자: 출처가 제공하는 외부 공고 ID
- 2차 식별자: 어댑터가 생성한 안정적인 `sourceItemKey`
- 보조 식별자: 추적 파라미터를 제거한 canonical 지원 URL. 여러 직무가 같은 지원 폼을 공유할 수 있으므로 단독 고유키로 사용하지 않는다.
- `identityFingerprint`: 기업, 정규화 제목, 지역, 고용 형태, 안정적인 지원 대상처럼 가능한 한 변하지 않는 필드
- `contentHash`: 설명, 기술 스택, 경력, 마감일, 구조화 섹션처럼 변경 탐지에 사용하는 필드
- 신규: 기존 식별자가 없는 공고
- 변경: 식별자는 같고 내용 해시가 달라진 공고
- 출처 상태: `ACTIVE → MISSING_1 → MISSING_2 → CLOSED → ACTIVE`
- `FULL_SUCCESS`만 missing 상태를 증가시키며 부분 성공·실패·오래된 generation은 상태를 바꾸지 않는다.
- canonical 상태는 연결된 유효 출처가 하나라도 ACTIVE이면 OPEN이고 모두 CLOSED일 때만 CLOSED다.
- 여러 출처에서 같은 공고를 발견하면 canonical `JobPosting`은 하나만 유지하고 출처별 외부 ID·URL·최초/최종 발견 시각을 별도 기록한다.

### 6.5 Search

- 제목과 본문: Elasticsearch 전문 검색
- 한국어 제목과 본문은 Nori 분석기를 사용하고, 기술 스택·기업·지역은 `keyword` 필드로 별도 매핑한다.
- 제목은 전문 검색용 `text`와 정확 일치·집계용 `keyword`를 함께 갖는 multi-field로 구성한다.
- 기술 스택, 지역, 경력, 기업, 상태: keyword 또는 numeric 필터
- 정렬: 최신 등록, 마감 임박, 관련도
- 검색 색인은 Kafka 이벤트로 갱신한다.
- Search Consumer는 문서의 현재 `postingVersion`보다 낮은 이벤트를 무시하고 같은 버전의 재적용은 허용한다.
- Elasticsearch external version 제어를 우선 사용하고 지원 제약이 있으면 애플리케이션 수준 버전 비교를 적용한다.
- 전체 재색인은 새 index 생성 → MySQL 기준 watermark 기록 → 전체 적재 → watermark 이후 Outbox catch-up → 건수·샘플 검증 → alias 원자 전환 → 이전 index 보존 후 제거 순서로 수행한다.
- 검색 캐시는 관련 조합 키를 열거해 삭제하지 않고 `search:{postingDataVersion}:{queryHash}` 버전 네임스페이스를 사용한다.

### 6.6 Notification

- `posting.created`, `posting.closed`, `posting.reopened` 이벤트를 구독한다.
- 사용자 관심 기업·직무·기술 스택과 필터가 일치할 때 `UserJobAlert`를 즉시 생성한다.
- 사용자 설정에 따라 즉시·1시간 묶음·일일 요약 발송 계획을 생성한다.
- `사용자 + sourceEventId`와 `알림함 + 채널`에 각각 고유 제약을 둔다.
- 외부 발송 성공 이후 provider message ID와 발송 시각을 기록한다.
- 영구 실패는 DLQ로 이동하고 관리자 재처리 API를 제공한다.
- 성공 여부를 확인할 수 없는 외부 발송은 `UNKNOWN`으로 보존하고 운영자 확인 없이 자동 재발송하지 않는다.

### 6.7 Analytics

- 일별 기술 스택 Top 10
- 요구 경력 구간별 기술 스택 분포
- 기업별 주간 신규·종료 공고 추이
- 지역별 공고 수 추이
- MVP에서는 MySQL 집계 테이블과 Elasticsearch Aggregation을 사용한다.
- 데이터가 커지면 분석 이벤트를 별도 OLAP 저장소로 투영하되 MVP에는 추가하지 않는다.

### 6.8 Resume Analysis

MVP 이후 추가한다.

- 이력서 원문은 MinIO/S3에 암호화 저장하고 MySQL에는 메타데이터만 저장한다.
- 파일 업로드, 텍스트 추출, 개인정보 마스킹, AI 분석을 비동기 작업으로 분리한다.
- AI 공급자는 `ResumeAnalysisPort` 뒤에 두어 교체 가능하게 한다.
- 채용공고 요구 역량과 이력서의 근거 문장을 함께 제시한다.
- 점수만 제공하지 않고 부족한 역량, 판단 근거, 개선 문장 후보를 반환한다.
- 사용자 확인 없이 이력서 내용을 외부로 공개하거나 기업에 전송하지 않는다.

## 7. 핵심 데이터 모델

| 테이블 | 핵심 역할 |
|---|---|
| `users` | 사용자 계정과 상태 |
| `email_verifications` | 이메일 인증 토큰 해시와 만료·사용 상태 |
| `refresh_tokens` | family·rotation·재사용 감지를 포함한 로그인 세션 |
| `companies` | 기업 기준 정보 |
| `job_sources` | 기업별 출처, 다음 실행 시각, lease, 마지막 scheduled/applied generation |
| `watch_subscriptions` | 사용자 관심 기업과 지역·경력 필터 |
| `watch_job_roles` | 사용자가 관심 등록한 직무 |
| `watch_skills` | 사용자가 관심 등록한 기술 스택 |
| `notification_channels` | 이메일·Discord 채널 설정 |
| `notification_schedules` | 즉시·1시간·일일·외부 발송 안 함 설정 |
| `crawl_runs` | 출처별 generation과 수집·처리 상태 |
| `collected_posting_staging` | CrawlRun별 수집 결과의 durable batch staging |
| `crawl_observations` | 출처별 각 수집에서 관찰된 공고와 원본 참조 |
| `job_postings` | 여러 출처를 통합한 canonical 상태와 postingVersion |
| `job_posting_sources` | 출처별 sourceItemKey, 상태, identity fingerprint, content hash |
| `posting_merge_candidates` | 자동 병합하지 않은 유사도 후보와 검토 상태 |
| `job_posting_snapshots` | 변경 이력과 내용 해시 |
| `posting_skills` | 공고와 기술 스택의 다대다 관계 |
| `user_job_alerts` | 사용자 알림함과 읽음 상태 |
| `notification_deliveries` | 외부 메시지의 상태와 UNKNOWN을 포함한 발송 결과 |
| `notification_delivery_items` | 외부 메시지와 포함된 알림함 항목 연결 |
| `notification_digest_batches` | 1시간·일일 요약 발송 묶음 |
| `outbox_events` | lease·재시도·aggregateVersion을 포함한 발행 대기 이벤트 |
| `processed_events` | 소비자별 처리 완료 이벤트 |
| `daily_skill_stats` | 일별 기술 스택 집계 |
| `resume_documents` | 이력서 파일 메타데이터와 분석 상태 |

### 7.1 주요 제약과 인덱스

```text
companies
  UNIQUE(normalized_name)

job_sources
  UNIQUE(source_type, external_company_key)
  INDEX(enabled, next_crawl_at, priority_score)
  INDEX(lease_until)

crawl_runs
  UNIQUE(job_source_id, generation)
  INDEX(status, updated_at)

collected_posting_staging
  UNIQUE(crawl_run_id, source_item_key)
  INDEX(crawl_run_id, id)

job_postings
  INDEX(company_id, status, published_at DESC)
  INDEX(status, expires_at)
  INDEX(posting_version)

job_posting_sources
  UNIQUE(job_source_id, external_posting_id)
  UNIQUE(job_source_id, source_item_key)
  INDEX(job_source_id, canonical_url)
  INDEX(job_source_id, status, last_seen_generation)
  INDEX(job_posting_id, last_seen_at)

posting_merge_candidates
  UNIQUE(job_posting_source_id, candidate_job_posting_id)
  INDEX(review_status, similarity_score DESC)

crawl_observations
  UNIQUE(crawl_run_id, job_source_id, source_item_key)
  INDEX(job_posting_source_id, observed_at DESC)

posting_skills
  UNIQUE(job_posting_id, skill_id)
  INDEX(skill_id, job_posting_id)

user_job_alerts
  UNIQUE(user_id, source_event_id)
  INDEX(user_id, read_at, created_at DESC)

notification_deliveries
  INDEX(status, next_retry_at)

notification_delivery_items
  UNIQUE(user_job_alert_id, channel_id)
  INDEX(notification_delivery_id)

notification_digest_batches
  UNIQUE(user_id, channel_id, cadence, window_start)
  INDEX(status, scheduled_at)

outbox_events
  INDEX(status, available_at)
  INDEX(claim_until)
  UNIQUE(aggregate_type, aggregate_id, aggregate_version, event_type)

processed_events
  UNIQUE(consumer_name, event_id)
```

인덱스는 예측만으로 추가하지 않는다. 대표 검색 쿼리와 100만 건 이상의 생성 데이터를 대상으로 `EXPLAIN ANALYZE`, p95 지연 시간, 쓰기 비용을 함께 측정한다.

### 7.2 JPA와 QueryDSL 사용 원칙

- Aggregate 저장과 단순 식별자 조회는 Spring Data JPA Repository를 사용한다.
- 관심 기업 목록, 공고 관리 조회, 통계처럼 조건이 조합되는 쿼리는 QueryDSL 전용 Repository에서 구현한다.
- 키워드 전문 검색과 관련도 정렬은 QueryDSL로 흉내 내지 않고 Spring Data Elasticsearch를 사용한다.
- API 응답용 복합 조회는 Entity 전체를 불러오지 않고 QueryDSL DTO Projection으로 필요한 컬럼만 조회한다.
- `fetch join`, EntityGraph, Batch Fetch를 조회 특성에 맞게 사용하고 테스트에서 N+1 발생 여부를 확인한다.
- 대량 공고 처리 시 영속성 컨텍스트를 주기적으로 `flush`·`clear`하여 메모리 증가와 불필요한 변경 감지를 제한한다.
- Outbox 선점, 벌크 갱신처럼 JPA만으로 락 또는 처리량 요구를 만족하기 어려운 경우에는 근거가 되는 실행 계획과 성능 측정을 남기고 격리된 Repository 구현에서만 최적화한다.
- Entity를 API 응답으로 직접 노출하지 않으며, 도메인 모델·영속 Entity·응답 DTO의 경계를 유지한다.

### 7.3 상태 전이와 시스템 불변식

모든 상태 전이는 허용된 현재 상태와 version을 조건으로 하는 원자적 갱신으로 수행한다. `UPDATE ... WHERE id = ? AND status IN (...) AND version = ?`의 영향 행이 1개일 때만 성공으로 간주하며, JPA에서는 `@Version` 또는 명시적 조건부 QueryDSL/벌크 쿼리를 사용한다. 종료 상태의 역행은 아래에 명시된 재오픈·재시도 전이 외에는 허용하지 않는다.

#### CrawlRun

```text
REQUESTED → COLLECTING ─┬→ COLLECTED_FULL → PROCESSING → PROCESSED
                       ├→ COLLECTED_PARTIAL → PROCESSING → PROCESSED
                       └→ FAILED (terminal)
```

`FAILED`는 수집 실패의 종료 상태이므로 Processing으로 진행하지 않는다. 처리 재시도는 상태를 이전 단계로 되돌리지 않고 processing lease와 attempt count로 표현한다.

#### JobPostingSource

```text
ACTIVE → MISSING_1 → MISSING_2 → CLOSED
  ▲                              │
  └──────── 재관찰 ──────────────┘
```

`FULL_SUCCESS`의 최신 generation만 missing 단계를 증가시킨다. `PARTIAL_SUCCESS`, `FAILED`, 낮거나 같은 generation은 상태를 변경하지 않는다. 명시적 종료는 source를 CLOSED로 만들며 다시 관찰되면 ACTIVE로 전환한다.

#### JobPosting

```text
OPEN --내용 변경--> OPEN       : posting.updated
OPEN -------------> CLOSED     : posting.closed
CLOSED ------------> OPEN      : posting.reopened
최초 생성 ----------> OPEN      : posting.created
```

저장 상태는 `OPEN|CLOSED`로 유지하고 CREATED·UPDATED·CLOSED·REOPENED는 `postingVersion`이 증가하는 이벤트 전이로 표현한다.

#### NotificationDelivery

```text
PENDING → CLAIMED → SENT
              ├──→ RETRY_WAIT → CLAIMED
              ├──→ PERMANENT_FAILURE
              └──→ UNKNOWN
```

`UNKNOWN`은 공급자 성공 여부를 확인할 수 없는 상태이며 자동 재발송하지 않는다.

#### OutboxEvent

```text
PENDING → CLAIMED → PUBLISHED
             └──→ RETRY_WAIT → CLAIMED
```

`CLAIMED` 상태가 `claim_until`을 넘으면 재선점할 수 있다. Kafka 발행 성공 후 `PUBLISHED` 기록 전에 장애가 발생하면 중복 발행을 허용하며 소비자가 event ID와 aggregate version으로 흡수한다.

#### 인증 토큰

```text
EmailVerification: PENDING → VERIFIED | EXPIRED
RefreshToken: ACTIVE → ROTATED | REVOKED | REUSE_DETECTED
```

이메일 인증은 `PENDING` 조건부 갱신에 성공한 한 요청만 `VERIFIED`가 된다. Refresh Token을 회전하면 기존 토큰은 `ROTATED`가 되며, 이미 회전된 토큰이 다시 제출되면 `REUSE_DETECTED`로 기록하고 같은 family의 ACTIVE 토큰을 모두 `REVOKED`로 변경한다.

#### 반드시 지키는 불변식

1. 출처별 한 `crawlGeneration`은 하나의 `crawlRunId`만 가진다.
2. `crawlGeneration <= last_applied_generation`인 결과는 공고 상태를 변경하지 않는다.
3. 실패·부분 수집·오래된 generation은 missing 단계를 증가시키지 않는다.
4. canonical 공고는 연결된 유효 출처가 하나라도 ACTIVE이면 CLOSED가 될 수 없다.
5. DB Consumer의 `processed_events` 삽입, 도메인 변경, 후속 Outbox 삽입은 하나의 MySQL 트랜잭션이다.
6. `processed_events(consumer_name, event_id)` 고유 제약 충돌은 정상적인 중복 no-op으로 처리한다.
7. 모든 공고 이벤트는 단조 증가하는 `postingVersion`을 가진다.
8. Elasticsearch와 분석 projection은 현재 버전보다 낮은 이벤트를 무시하고 같은 버전 재적용을 허용한다.
9. 내부 알림함은 `sourceEventId`를 기준으로 중복을 막는다.
10. 공급자가 멱등성을 제공하지 않으면 외부 알림 exactly-once를 약속하지 않는다.
11. Redis 장애가 외부 사이트 rate limit 우회로 이어져서는 안 된다.
12. 관리자의 수동 수집도 Scheduler와 같은 CrawlRequest 생성 경로와 불변식을 사용한다.

## 8. Kafka 이벤트 설계

### 8.1 주요 토픽

| 토픽 | 생산자 | 소비자 | 파티션 키 |
|---|---|---|---|
| `crawl.requested.v1` | Scheduler/Outbox | Collector | `jobSourceId` |
| `crawl.completed.v1` | Collector | Processor | `jobSourceId` |
| `crawl.failed.v1` | Collector | Monitoring | `jobSourceId` |
| `posting.created.v1` | Processor/Outbox | Search, Notification, Analytics, Resume Guide | `jobPostingId` |
| `posting.updated.v1` | Processor/Outbox | Search, Analytics, Resume Guide | `jobPostingId` |
| `posting.closed.v1` | Processor/Outbox | Search, Notification, Analytics | `jobPostingId` |
| `posting.reopened.v1` | Processor/Outbox | Search, Notification, Analytics, Resume Guide | `jobPostingId` |
| `notification.requested.v1` | Notification Planner | Notification Sender | `userId` |
| `email.verification.requested.v1` | Identity/Outbox | Email Sender | `userId` |

모든 이벤트는 `eventId`, `eventType`, `eventVersion`, `occurredAt`, `correlationId`, `aggregateId`, `aggregateVersion`, `payload`를 포함한다. 수집 이벤트는 `crawlRunId`와 `crawlGeneration`, 공고 이벤트는 `postingVersion`을 필수로 포함한다. `crawl.completed` payload에는 공고 목록이나 원문을 넣지 않고 durable staging을 찾는 참조와 집계 메타데이터만 넣는다. 스키마 변경은 하위 호환을 우선하고 호환되지 않는 변경은 새 버전 토픽으로 분리한다.

### 8.2 전달과 순서 보장

- Kafka의 exactly-once 표현에 의존하지 않고 Outbox와 소비자 멱등성으로 결과를 보장한다.
- 같은 공고 이벤트는 `jobPostingId`를 파티션 키로 사용하지만 파티션 순서만 신뢰하지 않고 `postingVersion`을 검증한다.
- 소비자는 DB 반영이 끝난 뒤 오프셋을 커밋한다.
- MySQL을 변경하는 Consumer는 `processed_events` 삽입, 도메인 변경, 후속 Outbox 삽입을 하나의 트랜잭션으로 커밋한다.
- 중복 이벤트의 `processed_events` 고유 제약 충돌은 오류 재시도가 아니라 정상 no-op으로 처리한다.
- Elasticsearch Consumer는 DB 트랜잭션에 묶을 수 없으므로 낮은 `postingVersion`을 무시하고 같은 버전 재적용을 허용한다.
- Search, Notification, Analytics, Resume Guide는 서로 다른 consumer group을 사용해 같은 공고 이벤트를 독립적으로 받는다.
- Resume Guide Consumer는 AI 단계에서만 활성화하고 이력서 분석에 동의한 사용자만 대상으로 삼는다.

## 9. 캐싱 전략

| 대상 | 전략 | TTL/무효화 |
|---|---|---|
| 기업 목록 | Cache Aside | 10분, 기업 변경 시 삭제 |
| 공고 상세 | Cache Aside | 5분, 공고 이벤트로 삭제 |
| 인기 검색 결과 | Cache Aside | 1분, 조건에 관련된 공고 이벤트로 버전 증가 |
| 분석 Top 10 | 사전 계산 결과 캐시 | 1시간, 집계 완료 시 교체 |
| Collector 중복 실행 완화 | `SET NX PX` + 소유권 토큰 | correctness가 아닌 중복 HTTP 호출 감소용 2차 방어 |
| 사이트 호출 제한 | Redis Token Bucket | 사이트별 정책 |
| 인증·이메일 재발송 제한 | Sliding Window 또는 Token Bucket | 사용자·이메일·IP별 정책 |

Redis 장애 정책은 용도별로 다르게 적용한다.

- 조회 캐시 장애: MySQL 또는 Elasticsearch로 우회하는 fail-open. 캐시 장애가 쓰기와 이벤트 처리를 막지 않는다.
- 외부 사이트 rate limiter 장애: fail-closed 또는 출처별 보수적인 로컬 제한을 적용한다. 무제한 호출로 우회하지 않는다.
- Collector 보조 락 장애: durable `crawlRunId`와 `UNIQUE(job_source_id, generation)`으로 상태 중복은 막되, 안전한 호출 제한을 확보하지 못하면 외부 수집은 보류한다.
- 인증 rate limiter 장애: 보수적인 로컬 제한이나 일시 거부를 사용해 brute-force·메일 남용 방어를 유지한다.

캐시 적중률이 낮거나 무효화 비용이 큰 쿼리는 캐시 대상에서 제거한다.

## 10. 오류 처리와 복구

### 10.1 수집 오류

- 연결 오류와 5xx: 지수 백오프로 최대 3회 재시도
- 401·403·로봇 차단: 자동 재시도하지 않고 출처를 일시 중지
- 404: 출처 설정 오류 또는 페이지 이전으로 분류
- 파서 오류: 원본 샘플과 어댑터 버전을 기록하고 DLQ 전송
- 수집 실패 시 기존 공고를 종료 상태로 변경하지 않음
- 실패 횟수와 오류 종류를 Scheduler에 반영해 다음 수집 시각을 늦추고, 성공하면 기본 우선순위 주기로 복귀

### 10.2 메시지 오류

- 일시 오류는 재시도 토픽으로 이동한다.
- 영구 오류 또는 최대 재시도 초과 메시지는 DLQ로 이동한다.
- DLQ에는 실패 단계, 예외 분류, 원본 이벤트 ID, 재시도 횟수를 기록한다.
- 운영자가 원인을 수정한 뒤 단건 또는 묶음 재처리할 수 있다.
- Outbox Relay가 종료되어 claim이 남으면 `claim_until` 만료 후 다른 Relay가 다시 선점한다.
- Kafka 발행 후 `published_at` 기록 전에 장애가 나면 중복 발행을 허용하고 소비자 멱등성과 aggregate version으로 흡수한다.

### 10.3 외부 알림 오류

- 타임아웃과 429는 `Retry-After`를 존중한다.
- 잘못된 Discord Webhook은 채널을 비활성화하고 사용자에게 표시한다.
- 이메일의 영구 반송은 주소 상태에 반영한다.
- 성공 여부가 불명확한 타임아웃은 공급자 멱등 키 또는 message ID 조회가 가능할 때만 자동 대조·재시도한다.
- 둘 다 지원하지 않으면 `UNKNOWN`으로 전환하고 자동 재발송하지 않는다.

### 10.4 Scheduler 오류

- 프로세스 종료로 lease가 남으면 `lease_until` 만료 후 다른 Scheduler가 다시 선점한다.
- Outbox 저장 전 트랜잭션이 실패하면 선점과 다음 실행 시각 변경도 함께 롤백한다.
- Kafka 발행이 늦어져도 Outbox Relay가 재시도하며 Scheduler가 직접 같은 이벤트를 다시 만들지 않는다.
- 시스템 시간이 크게 어긋나지 않도록 운영 노드의 시간 동기화를 감시한다.

### 10.5 Processor 오류와 순서 역전

- Processor는 출처별 processing lease를 선점하고 시작 시와 최종 반영 직전에 generation을 다시 검증한다.
- 낮거나 같은 generation은 `STALE` 처리 결과만 기록하고 공고·missing 상태·최종 관찰 시각을 변경하지 않는다.
- 페이지 처리 도중 장애가 나면 같은 `crawlRunId`와 staging cursor로 재개하며 조건부 upsert로 이미 반영한 항목을 반복 변경하지 않는다.
- 더 높은 generation이 먼저 완료되면 뒤늦은 낮은 generation은 즉시 stale no-op이 된다.

## 11. API 범위

```text
POST   /api/v1/auth/signup
POST   /api/v1/auth/email-verifications
POST   /api/v1/auth/email-verifications/resend
POST   /api/v1/auth/login
POST   /api/v1/auth/refresh
POST   /api/v1/auth/logout

GET    /api/v1/companies
POST   /api/v1/watch-subscriptions
GET    /api/v1/watch-subscriptions
PATCH  /api/v1/watch-subscriptions/{id}
DELETE /api/v1/watch-subscriptions/{id}
PUT    /api/v1/watch-subscriptions/{id}/job-roles
PUT    /api/v1/watch-subscriptions/{id}/skills

POST   /api/v1/notification-channels/email
POST   /api/v1/notification-channels/discord
POST   /api/v1/notification-channels/{id}/test
PUT    /api/v1/notification-schedule

GET    /api/v1/alerts
PATCH  /api/v1/alerts/{id}/read
PATCH  /api/v1/alerts/read-all

GET    /api/v1/job-postings
GET    /api/v1/job-postings/{id}

POST   /api/v1/resumes
GET    /api/v1/resumes
GET    /api/v1/resumes/{id}
DELETE /api/v1/resumes/{id}

GET    /api/v1/analytics/skills/top
GET    /api/v1/analytics/career-levels
GET    /api/v1/analytics/companies/{companyId}/trend
GET    /api/v1/analytics/regions

POST   /api/v1/admin/job-sources/{id}/crawl
GET    /api/v1/admin/crawl-runs
GET    /api/v1/admin/dead-letters
POST   /api/v1/admin/dead-letters/{id}/replay
POST   /api/v1/admin/search/reindex

GET    /actuator/health
GET    /actuator/prometheus
```

관리용 수집 실행, DLQ 조회·재처리, 전체 재색인 API는 일반 사용자 API와 별도 권한으로 보호한다.

## 12. 보안과 개인정보

- Spring Security의 기본 거부 정책을 사용한다.
- 비밀번호, Webhook, Refresh Token, AI 공급자 키를 로그에 기록하지 않는다.
- Webhook은 키 버전을 포함해 애플리케이션 수준 암호화 후 저장하고 정기적으로 암호화 키를 회전한다.
- Discord Webhook은 HTTPS와 Discord 허용 hostname만 통과시키고 redirect를 금지한다.
- URL 검증 시 DNS 재해석을 고려해 연결 대상 IP를 다시 검사하고 private, loopback, link-local, metadata 주소를 차단한다.
- Notification Worker 네트워크에는 Discord·메일 공급자 egress allowlist를 적용한다.
- Webhook URL, redirect 위치, 응답 본문을 원문으로 로깅하지 않는다.
- Refresh Token family 재사용 탐지, cookie CSRF 방어, 이메일 인증 토큰 단일 사용을 보안 통합 테스트로 검증한다.
- 이력서 다운로드에는 소유권 검증과 짧은 만료의 서명 URL을 사용한다.
- 업로드 파일의 확장자, MIME, 크기, 악성 파일 여부를 검증한다.
- 로그와 트레이스에서 이력서 본문, 이메일, 인증 헤더를 마스킹한다.
- 계정 탈퇴와 보존 기간 만료 시 개인정보와 객체 저장소 파일을 삭제한다.
- 수집기는 robots.txt, 서비스 약관, 호출 빈도를 출처 등록 전에 확인한다.

## 13. 관측성

### 13.1 핵심 지표

- API 요청 수, 오류율, p50/p95/p99 지연 시간
- 출처별 수집 성공률, 소요 시간, 파싱 공고 수
- Scheduler 우선순위별 대기 출처 수, 선점 지연, lease 만료·재선점 수
- staging 항목 수·저장 시간, `crawl.completed` 메시지 크기, Processor 페이지 처리량
- stale generation 무시 수, source missing 전이 수, canonical 재오픈 수
- Kafka consumer lag, 재시도 수, DLQ 크기
- Outbox available/claimed 지연, claim 만료, 중복 발행 수
- 신규·변경·종료 탐지 수
- 알림 성공률, 재시도율, 발송 지연
- 알림함 생성 지연, 즉시·1시간·일일 요약별 대기 건수
- NotificationDelivery의 `UNKNOWN` 수와 운영 처리 시간
- Redis 적중률과 명령 지연
- MySQL 커넥션 풀 사용량과 느린 쿼리
- Elasticsearch 색인 지연과 검색 지연
- Elasticsearch 낮은 postingVersion 거부 수와 재색인 watermark catch-up 지연

### 13.2 상관관계

API 요청 또는 스케줄 실행에서 만든 `correlationId`를 Kafka 헤더, 구조화 로그, 트레이스에 전달한다. 한 공고가 수집되어 알림으로 이어지는 전체 경로를 동일한 ID로 추적할 수 있어야 한다.

## 14. 테스트 전략

### 14.1 단위 테스트

- Scheduler 우선순위 점수, 구간 경계, jitter, 실패 백오프 계산
- URL canonicalization과 추적 파라미터 제거
- 제목·지역·경력·기술 스택 정규화
- 안정적인 `sourceItemKey`, `identityFingerprint`, `contentHash`의 생성과 변경 독립성
- 정확 일치와 유사도 후보를 구분하는 다중 출처 중복 판정
- FULL/PARTIAL/FAILED/STALE별 source missing 전이와 canonical 종료·재오픈 판정
- crawlGeneration과 postingVersion 비교
- 알림 필터 매칭과 멱등 키 생성
- 즉시·1시간·일일·외부 발송 안 함의 발송 시각 계산

### 14.2 어댑터 계약 테스트

- API JSON, RSS XML, HTML Fixture를 사용해 수집 방식별 결과를 재현한다.
- 모든 어댑터가 동일한 필수 필드와 오류 분류를 반환하는지 검증한다.
- 제목·본문이 변경되어도 외부 ID가 없는 어댑터의 `sourceItemKey`가 안정적인지 검증한다.
- 정상, 빈 결과, 마크업 변경, 부분 필드, 중복 공고 사례를 포함한다.

### 14.3 통합 테스트

- Testcontainers로 MySQL, Kafka, Redis, Elasticsearch를 실제 실행한다.
- Spring Data JPA 매핑, QueryDSL 동적 조건, 페이징, 정렬 결과를 실제 MySQL에서 검증한다.
- Hibernate SQL 통계를 이용해 주요 조회의 쿼리 수와 N+1 회귀를 검증한다.
- Scheduler 인스턴스 여러 개가 동시에 실행되어도 같은 출처의 `crawl.requested`가 하나만 생성되는지 검증한다.
- 같은 `crawl.requested`를 중복 소비해도 하나의 `crawlRunId` 결과와 하나의 완료 Outbox만 확정되는지 검증한다.
- 수천 건 수집 결과가 Kafka payload가 아니라 staging에 저장되고 완료 이벤트는 고정 크기 참조만 포함하는지 검증한다.
- Run 102가 Run 101보다 먼저 완료될 때 Run 101이 최신 상태·missing count를 덮어쓰지 못하는지 검증한다.
- 동일 공고를 서로 다른 출처에서 수집했을 때 하나의 `job_postings`와 여러 `job_posting_sources`가 생성되는지 검증한다.
- 하나의 출처가 닫혀도 다른 출처가 ACTIVE이면 canonical 공고가 OPEN인지, 재관찰 시 `posting.reopened`가 발생하는지 검증한다.
- Outbox claim 만료, 발행 후 DB 표시 전 장애, 중복·역순 이벤트, 재시도와 DLQ를 검증한다.
- `processed_events` 삽입 후 도메인 변경 전 장애와 도메인 변경 후 commit 전 장애를 주입해 하나의 트랜잭션으로 롤백되는지 검증한다.
- Elasticsearch가 낮은 postingVersion을 무시하고 재색인 watermark 이후 이벤트를 catch-up한 뒤 alias를 전환하는지 검증한다.
- WireMock으로 이메일·Discord 응답과 429·5xx·타임아웃을 재현한다.
- 알림함은 sourceEventId당 한 번 생성되고 CLOSED → REOPENED → CLOSED 알림이 각각 생성되는지 검증한다.
- 공급자 성공 후 응답 유실을 재현해 멱등 기능이 없을 때 `UNKNOWN`이 되고 자동 재발송되지 않는지 검증한다.
- Redis 장애에서 조회 캐시는 우회하지만 외부 사이트 rate limit은 무제한 호출로 우회하지 않는지 검증한다.
- Discord Webhook의 redirect, 사설 IP, DNS 재해석, 비허용 hostname을 차단하는 SSRF 테스트를 수행한다.
- Refresh Token 재사용 시 family 전체 폐기, CSRF 거부, 이메일 인증 토큰 단일 사용을 검증한다.

### 14.4 엔드투엔드 테스트

```text
관심 기업 등록
→ Scheduler 우선순위 계산과 수집 요청
→ API/RSS/HTML Fixture 또는 테스트 채용 페이지 수집
→ staging 저장과 crawlRunId 참조 이벤트
→ 신규 공고 저장
→ 검색 색인
→ 알림함 생성
→ 설정 주기에 따른 Discord 테스트 서버 수신
→ 같은 이벤트 재처리
→ 내부 알림함 중복 없음과 외부 발송 상태 확인
```

### 14.5 성능 테스트

- 100만 공고와 1,000만 기술 스택 연결 데이터를 생성한다.
- 검색 API p95 300ms 이하를 목표로 측정한다.
- 일반 조회 API p95 200ms 이하를 목표로 측정한다.
- 처리 워커는 단일 인스턴스 기준 초당 100개 이벤트를 시작 목표로 삼는다.
- 10,000개 공고 수집에서도 `crawl.completed` 이벤트를 64KiB 이하로 유지하고 staging 페이지 크기별 처리량·트랜잭션 시간을 비교한다.
- Collector 외부 I/O 가상 스레드 수와 Processor executor 수는 MySQL 커넥션 풀과 분리해 부하 테스트로 상한을 정한다.
- 목표를 충족하지 못하면 쿼리 실행 계획, 락 대기, consumer lag, GC를 순서대로 분석한다.
- 성능 수치는 개발 장비와 테스트 조건을 함께 기록하며 실제 운영 성능으로 과장하지 않는다.

## 15. 단계별 구현 계획

### 단계 0 — 기반 정리

- 손상된 기존 Gradle 구성을 Java 21 멀티프로젝트로 재구성
- Spring Boot BOM과 Spring Data Elasticsearch 공식 호환표를 기준으로 버전 잠금
- 모듈 의존성 규칙과 공통 오류 응답 정의
- Docker Compose로 MySQL, Kafka, Redis, Elasticsearch와 Kibana 구성
- CI에서 컴파일, 단위 테스트, 아키텍처 테스트 실행

### 단계 1 — 최소 수직 흐름

- 이메일 인증 사용자와 관심 기업·직무·기술 스택 등록
- Scheduler의 `next_crawl_at`, lease, crawlGeneration, durable CrawlRun 흐름
- 공식 기업 1곳 실제 API·RSS·HTML 중 가능한 최상위 방식으로 수집
- MySQL staging → 작은 참조 이벤트 → 페이지 처리 워커
- source 상태와 canonical 상태를 분리한 신규·종료·재오픈 탐지
- postingVersion과 DB Consumer 원자적 멱등성
- 알림함과 즉시 Discord 알림
- 내부 알림함 정확히 한 번, 외부 알림 UNKNOWN 상태와 중복 최소화

### 단계 2 — MVP 완성

- 공식 기업 3~5곳으로 확장
- 사람인·원티드·잡코리아 Fixture 어댑터
- 이메일 알림과 즉시·1시간·일일 요약 발송
- Elasticsearch 버전 소비와 watermark/alias 재색인
- Discord SSRF 방어와 Refresh Token family 재사용 탐지
- 기술·기업·지역·경력 기본 통계
- DLQ 재처리와 운영 대시보드

### 단계 3 — 대용량·성능 실험

- 100만 건 이상 데이터 생성기
- 인덱스 전후 `EXPLAIN ANALYZE` 비교
- Redis 캐시 전후 부하 테스트
- Kafka 파티션과 consumer 수 변화 실험
- staging 페이지 크기와 Processor 트랜잭션 크기 비교
- 순서 역전·중복 Outbox·Redis rate limiter 장애 주입
- Scheduler 우선순위·수집 주기별 외부 호출량과 탐지 지연 비교
- 장애 주입과 복구 시간 측정
- 결과를 재현 가능한 성능 보고서로 기록

### 단계 4 — AI 이력서 분석

- 이력서 업로드와 비동기 텍스트 추출
- 개인정보 마스킹
- 공고 요구 역량 추출과 이력서 근거 매칭
- 부족한 기술과 경력기술서 개선 포인트 제안
- 프롬프트·모델 버전과 사용자 피드백 기록

### 단계 5 — 서비스 분리 실험

- 수집 또는 알림 모듈 하나를 별도 배포 단위로 분리
- 분리 전후 장애 범위, 배포 독립성, 운영 비용 비교
- 학습 목적이 아닌 운영상 이점이 확인될 때만 추가 분리

## 16. 백엔드 학습 결과물

각 단계는 코드만 제출하지 않고 다음 근거를 남긴다.

- 아키텍처 결정 기록(ADR)
- 이벤트 계약과 상태 전이표
- 실패를 재현하는 Broken 테스트와 수정된 Green 테스트
- 인덱스 전후 실행 계획
- JPA N+1 재현과 QueryDSL 조회 최적화 근거
- 캐시 전후 처리량·지연 시간
- Kafka 중복·재처리·DLQ 시나리오
- 장애 주입과 복구 기록
- 대시보드 화면과 운영 Runbook
- 설계 선택과 트레이드오프를 설명하는 면접용 요약

## 17. 최종 인수 조건

- `docker compose up` 이후 모든 인프라와 애플리케이션이 기동한다.
- 공식 기업 3곳 이상에서 실제 공고를 수집한다.
- 동일 수집 결과를 반복 처리해도 공고와 내부 알림함이 중복되지 않는다.
- Scheduler 여러 인스턴스가 동시에 실행되어도 같은 출처를 중복 선점하지 않는다.
- 최근 공고 빈도와 관심 사용자 수 변화가 다음 수집 주기에 반영된다.
- API·RSS·HTML 어댑터가 동일한 `CollectedPosting` 계약을 만족한다.
- 공고 수와 무관하게 Kafka 완료 이벤트에는 batch reference만 포함되고 실제 항목은 MySQL staging에서 조회된다.
- 완료 순서가 뒤집힌 CrawlRun에서 낮은 generation이 최신 상태를 덮어쓰지 않는다.
- 여러 출처의 동일 공고가 하나의 canonical 공고와 여러 출처 이력으로 저장된다.
- 일부 출처가 닫혀도 다른 유효 출처가 ACTIVE이면 canonical 공고가 종료되지 않는다.
- 부분·실패·오래된 수집은 missing 상태를 증가시키지 않으며 재관찰 시 공고가 재오픈된다.
- 신규·변경·종료·재오픈 이벤트가 postingVersion 순서대로 검색 결과와 알림에 반영된다.
- 내부 알림함은 sourceEventId당 정확히 한 번 생성된다.
- 외부 발송은 공급자 멱등·조회 기능을 사용하고, 확인 불가능한 결과는 UNKNOWN으로 남아 자동 재발송되지 않는다.
- Kafka, Redis, MySQL, Elasticsearch 중 하나의 일시 장애 이후 재처리로 정상 상태를 회복한다.
- 검색·조회 API의 성능 목표와 측정 조건이 보고서에 기록된다.
- 비밀값과 이력서 개인정보가 로그, Git, API 오류 응답에 노출되지 않는다.
- 각 핵심 기능은 자동 테스트 또는 재현 가능한 운영 검증 절차를 가진다.

## 18. 주요 의사결정 요약

| 항목 | 결정 |
|---|---|
| 프로젝트 목적 | 학습과 실제 서비스 배포를 단계적으로 모두 달성 |
| 초기 수집 범위 | 공식 기업 페이지 실제 수집, 채용 플랫폼 Fixture 어댑터 |
| MVP 규모 | 공식 기업 3~5곳, 검색·이메일/Discord·기본 통계 |
| 구조 | 모듈러 모놀리스 코드베이스 + 독립 실행 워커 |
| 스케줄링 | 우선순위 기반 동적 주기 + MySQL lease + crawlGeneration + Outbox |
| 수집 우선순위 | 공식 API → RSS → HTML → 필요 시 브라우저 |
| 수집 결과 전달 | MySQL staging 저장 + Kafka에는 crawlRunId 참조만 전달 |
| 수집 순서 | 출처별 last scheduled/applied generation으로 역전 방지 |
| 원본 저장소 | MySQL |
| 영속성 | Spring Data JPA |
| 동적 DB 조회 | QueryDSL |
| 이벤트 전달 | Kafka + Transactional Outbox |
| 중복 방지 | processed event·도메인 변경·후속 Outbox의 단일 트랜잭션 |
| 공고 식별 | identityFingerprint와 contentHash 분리 |
| 공고 통합 | 출처 상태·canonical 상태·merge candidate 분리 |
| 검색 | postingVersion 검증 + watermark catch-up + alias 재색인 |
| 캐시 | 조회 fail-open, 외부 rate limit fail-closed |
| 알림 | 내부 정확히 한 번, 외부는 UNKNOWN을 포함한 중복 최소화 |
| 인증 | Refresh Token family rotation·재사용 탐지·CSRF 방어 |
| AI | MVP 이후 독립 포트로 추가 |
| 서비스 분리 | 운영상 근거가 생긴 모듈부터 점진 분리 |
