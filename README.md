# JobRadar

JobRadar는 관심 기업의 공식 채용 정보를 주기적으로 수집해 신규·변경·종료·재오픈 공고를 탐지하고, 검색·통계·알림으로 제공하는 Java 21 백엔드 프로젝트다. 한 저장소의 명확한 도메인 모듈을 API와 독립 워커 프로세스로 실행하며, MySQL을 원본 저장소로 사용하고 Kafka Transactional Outbox로 후속 처리를 연결한다.

- [전체 제품 설계](2026-08-08-jobradar-design.md)
- [기반 상세 설계](docs/superpowers/specs/2026-08-09-jobradar-foundation-design.md)
- [구현 계획](docs/superpowers/plans/2026-08-09-jobradar-foundation-implementation.md)
- [운영 Runbook](docs/runbooks/operations.md)
- [성능 검증 보고서](docs/performance/2026-08-09-performance-report.md)
- [릴리스 검증 기록](docs/verification/2026-08-09-release-verification.md)

## 구현 범위

```mermaid
flowchart LR
    API[API Server] --> MySQL[(MySQL)]
    Scheduler[Scheduler] --> MySQL
    Scheduler --> Outbox[(Transactional Outbox)]
    OutboxRelay[Outbox Relay] --> Kafka[(Kafka)]
    Kafka --> Collector[Collector]
    Collector --> Staging[(MySQL staging)]
    Collector --> Outbox
    Kafka --> Processor[Processor]
    Processor --> MySQL
    Processor --> Outbox
    Kafka --> SearchWorker[Search Worker]
    SearchWorker --> ES[(Elasticsearch + Nori)]
    Kafka --> Notification[Notification Worker]
    Notification --> MySQL
    Kafka --> Analytics[Analytics Worker]
    Analytics --> MySQL
    API --> Redis[(Redis cache)]
    Collector --> Redis
```

현재 다음 기능이 동작한다.

- 관리자 기업·출처 등록, MySQL lease 기반 동적 스케줄링, 수동 수집 요청
- Ashby·Greenhouse 공식 API 수집과 사람인 RSS·원티드/잡코리아 HTML Fixture 어댑터
- MySQL staging 참조형 Kafka 이벤트, generation 역전 방지, canonical 공고·출처 이력·버전 관리
- BCrypt, JWT access token, 회전형 refresh token family, 재사용 탐지, 이메일 검증 상태, `USER`/`ADMIN` 권한
- 관심 기업·지역·경력·직무·기술 조건, 내부 알림함 exactly-once, 즉시·1시간·일일 발송 계획
- 이메일·Discord 발송, 재시도 lease, 결과 불명 시 `UNKNOWN` 보존
- Elasticsearch 9 + Nori 검색, Redis cache-aside, 버전 순서 보장, 중단 후 재개 가능한 alias 재색인
- 기술·경력·기업·지역 통계, Kafka DLQ 저장·운영자 재처리
- Prometheus 경보와 Grafana 대시보드

## 요구 사항

- JDK 21
- Docker와 Docker Compose
- 예시 명령의 JSON 처리를 위한 `jq`

시스템 Gradle은 필요하지 않으며 저장소의 Gradle Wrapper를 사용한다.

## 로컬 전체 실행

환경 파일을 만들고 비밀값을 채운다.

```bash
cp .env.example .env
openssl rand -base64 32
openssl rand -base64 32
```

두 출력값을 각각 `.env`의 `IDENTITY_JWT_SECRET`, `IDENTITY_ENCRYPTION_KEY`에 넣는다. 로컬 관리자를 한 번 생성하려면 다음 값도 설정한다.

```dotenv
BOOTSTRAP_ADMIN_EMAIL=admin@jobradar.local
BOOTSTRAP_ADMIN_PASSWORD=12자-이상의-고유한-비밀번호
```

첫 생성과 로그인 확인 후 `.env`에서 bootstrap 비밀번호를 제거하고 API 컨테이너를 재생성한다. 이미 활성화된 관리자가 존재하면 bootstrap은 계정을 덮어쓰지 않지만, 평문 비밀번호를 환경에 계속 두지 않는 편이 안전하다. `.env`는 Git에 포함되지 않는다.

모든 애플리케이션, 검색, 관측 스택을 시작한다.

```bash
docker compose --profile apps --profile search --profile observability \
  up -d --build --wait
docker compose --profile apps --profile search --profile observability ps
```

Kibana는 검색 처리에 필수인 서비스가 아니며 메모리를 많이 사용하므로 별도 프로필로 시작한다. Docker Desktop 메모리가 8GiB 이하라면 위 핵심 스택이 모두 healthy가 된 뒤 실행하는 것을 권장한다.

```bash
docker compose --profile search --profile search-ui up -d --wait kibana
```

| 서비스 | 주소 |
|---|---|
| API / health | `http://localhost:8080` / `/actuator/health` |
| Elasticsearch | `http://localhost:9200` |
| Kibana (선택) | `http://localhost:5601` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |

Grafana 로컬 기본 계정은 `.env`의 `GRAFANA_ADMIN_USER`와 `GRAFANA_ADMIN_PASSWORD`다. 실제 환경에서는 반드시 변경한다.

MySQL·Kafka·Redis만 실행하려면 서비스 이름을 명시한다.

```bash
docker compose up -d --wait mysql kafka redis
```

정상 종료는 데이터를 보존한다.

```bash
docker compose --profile apps --profile search --profile search-ui --profile observability down
```

`docker compose down -v`는 MySQL·Elasticsearch·Redis·Prometheus·Grafana 데이터를 복구할 수 없게 삭제하므로 초기화가 명확히 필요할 때만 사용한다.

## 관리자 로그인과 수집 E2E

Bootstrap 관리자로 로그인해 access token을 받는다.

```bash
ACCESS_TOKEN=$(curl --silent http://localhost:8080/api/v1/auth/login \
  --header 'Content-Type: application/json' \
  --data '{"email":"admin@jobradar.local","password":"12자-이상의-고유한-비밀번호"}' \
  | jq -r '.accessToken')
```

Fixture 기업과 HTML 출처를 등록하고 전체 비동기 파이프라인을 실행한다.

```bash
COMPANY_ID=$(curl --silent http://localhost:8080/api/admin/companies \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" \
  --header 'Content-Type: application/json' \
  --data '{"name":"Wanted Fixture"}' | jq -r '.id')

SOURCE_ID=$(curl --silent http://localhost:8080/api/admin/job-sources \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" \
  --header 'Content-Type: application/json' \
  --data "{\"companyId\":${COMPANY_ID},\"sourceType\":\"HTML\",\"externalCompanyKey\":\"wanted-fixture\",\"configuration\":{\"fixture\":\"fixtures/wanted-jobs.html\"},\"crawlIntervalSeconds\":3600}" \
  | jq -r '.id')

curl --silent "http://localhost:8080/api/admin/job-sources/${SOURCE_ID}/crawl" \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq

curl --silent http://localhost:8080/api/admin/crawl-runs \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq
curl --silent 'http://localhost:8080/api/postings?afterId=0&size=100' | jq
curl --silent 'http://localhost:8080/api/v1/job-postings?query=backend' | jq
```

출처 생성 직후 Scheduler가 먼저 실행할 수 있으므로 수동 실행 generation이 2 이상일 수 있다. generation은 출처별 단조 증가하며 늦게 끝난 과거 generation은 최신 상태를 덮어쓰지 않는다.

### 출처 설정 예시

`configuration`만 아래처럼 바꾸어 동일한 관리자 API로 등록한다.

| 목적 | `sourceType` | `configuration` |
|---|---|---|
| OpenAI 공식 채용 | `API` | `{"provider":"ASHBY","board":"openai","rateLimitCapacity":5,"rateLimitRefillSeconds":60}` |
| Linear 공식 채용 | `API` | `{"provider":"ASHBY","board":"linear"}` |
| Cloudflare 공식 채용 | `API` | `{"provider":"GREENHOUSE","board":"cloudflare"}` |
| 사람인 모의 RSS | `RSS` | `{"fixture":"fixtures/saramin-jobs.xml"}` |
| 원티드 모의 HTML | `HTML` | `{"fixture":"fixtures/wanted-jobs.html"}` |
| 잡코리아 모의 HTML | `HTML` | `{"fixture":"fixtures/jobkorea-jobs.html"}` |
| 결정적 JSON 테스트 | `FIXTURE` | `{"fixture":"fixtures/openai-jobs.json"}` |

API 어댑터는 HTTPS 고정 endpoint, 응답 크기·timeout 제한, redirect 차단, Redis 기반 출처별 rate limit을 적용한다. RSS/HTML은 설계상 외부 채용 플랫폼을 재현하는 classpath Fixture 전용이며 경로 이탈, XML 외부 엔티티, DTD를 차단한다. JavaScript 렌더링이 꼭 필요한 공식 출처가 현재 3개 수집 대상에는 없어 `BROWSER` 구현은 의도적으로 포함하지 않았다.

## API 개요

모든 응답은 `X-Correlation-Id`를 반환한다. 오류는 공통 `ApiError` 형식이다.

| 접근 | Method | Path | 역할 |
|---|---|---|---|
| 공개 | `POST` | `/api/v1/auth/signup`, `/login`, `/refresh`, `/logout` | 계정과 토큰 lifecycle |
| 공개 | `POST` | `/api/v1/auth/email-verifications`, `/resend` | 이메일 검증 |
| 공개 | `GET` | `/api/postings`, `/api/postings/{id}` | cursor 기반 원본 조회 |
| 공개 | `GET` | `/api/v1/job-postings`, `/{id}` | Elasticsearch 검색과 상세 조회 |
| 공개 | `GET` | `/api/v1/analytics/**` | 기술·경력·기업·지역 통계 |
| 사용자 | `GET` | `/api/v1/companies` | 관심 등록용 기업 목록 |
| 사용자 | `POST/GET/PATCH/PUT/DELETE` | `/api/v1/watch-subscriptions/**` | 관심 조건 관리 |
| 사용자 | `GET/PATCH` | `/api/v1/alerts/**` | 알림함 조회·읽음 처리 |
| 사용자 | `PUT` | `/api/v1/notification-schedule` | `IMMEDIATE`·`HOURLY`·`DAILY` 설정 |
| 사용자 | `POST` | `/api/v1/notification-channels/email`, `/discord` | 외부 알림 채널 등록 |
| 관리자 | `POST/GET` | `/api/admin/companies`, `/job-sources`, `/crawl-runs` | 기업·출처·수집 운영 |
| 관리자 | `GET/POST` | `/api/v1/admin/dead-letters/**` | DLQ 조회·재처리 |
| 관리자 | `POST` | `/api/v1/admin/search/reindex` | 무중단 alias 재색인 |

사용자와 관리자 API는 `Authorization: Bearer <accessToken>`이 필요하다. Refresh·logout은 `Secure`, `HttpOnly`, `SameSite=Strict` refresh cookie와 Origin/CSRF 이중 검사를 사용하므로 브라우저 통합 환경은 HTTPS로 구성한다.

## 빌드와 테스트

전체 자동 테스트:

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
  ./gradlew clean test --no-daemon --max-workers=1
```

기본 테스트는 순수 도메인 규칙, Spring Modulith 경계, MySQL Testcontainers, Kafka 중복·DLQ, API 보안 계약을 포함한다. 다음 live 테스트는 해당 로컬 서비스 또는 인터넷을 실제로 사용하므로 명시적으로 실행한다.

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_SOURCE_TESTS=true \
  ./gradlew :adapters:source-api:test \
  --tests '*collectsThreeCurrentOfficialCompanyBoards' --rerun-tasks

JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_ELASTICSEARCH_TESTS=true \
  ./gradlew :modules:search:test --tests '*ElasticsearchLiveIntegrationTest' --rerun-tasks

JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_REDIS_TESTS=true \
  ./gradlew :platform:redis:test --tests '*LiveIntegrationTest' --rerun-tasks
```

100만 공고 성능 측정 결과와 재현 스크립트는 [성능 보고서](docs/performance/2026-08-09-performance-report.md)에 있다. 로컬 측정 p95는 Elasticsearch cache miss 48.082ms, cache hit 3.451ms, MySQL cursor 목록 7.842ms, 단건 조회 7.563ms였다. 이는 개발 장비 결과이며 운영 SLO로 과장하지 않는다.

## 장애·보안 원칙

- MySQL이 canonical source of truth이며 Kafka 메시지에는 큰 수집 본문 대신 `crawlRunId` 참조만 담는다.
- Outbox와 consumer idempotency로 at-least-once 전달을 견디고, 잘못된 Kafka 이벤트는 MySQL DLQ와 `.DLT` topic에 보존한다.
- 조회 캐시는 Redis 장애 시 원본 저장소로 fail-open하지만 외부 API rate limit은 과호출을 막기 위해 fail-closed한다.
- 검색 색인은 `postingVersion`이 낮은 이벤트를 무시하며, 재색인은 새 인덱스 dual-write와 alias swap을 사용한다.
- 외부 알림은 성공을 확정할 수 없으면 `UNKNOWN`으로 남기고 자동 중복 발송하지 않는다.
- JWT·암호화 키, SMTP 인증, Discord webhook, 비밀번호와 개인정보를 Git이나 오류 응답에 넣지 않는다.

장애 확인, DLQ replay, 검색 재색인, 백업·복구 절차는 [운영 Runbook](docs/runbooks/operations.md)을 따른다.
