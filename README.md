# JobRadar

JobRadar는 관심 기업의 공식 채용 페이지를 수집해 신규·변경·종료 공고를 탐지하고 알리는 백엔드 학습 프로젝트다.

현재 구현된 기반 주기는 `JobSource → CrawlRun → staging → JobPosting → Outbox → Kafka` 수직 흐름이다. Scheduler, Collector, Processor, Outbox Relay는 각각 독립 프로세스로 실행된다. 상세 설계와 작업 순서는 다음 문서에 있다.

- [전체 설계](2026-08-08-jobradar-design.md)
- [기반 설계](docs/superpowers/specs/2026-08-09-jobradar-foundation-design.md)
- [구현 계획](docs/superpowers/plans/2026-08-09-jobradar-foundation-implementation.md)

## 요구 사항

- JDK 21
- Docker와 Docker Compose

시스템 Gradle은 필요하지 않으며 저장소의 Gradle Wrapper를 사용한다.

## 전체 애플리케이션 실행

```bash
cp .env.example .env
docker compose --profile apps up -d --build --wait
docker compose --profile apps ps
```

API는 `http://localhost:8080`, health는 `/actuator/health`, Prometheus 형식 지표는 `/actuator/prometheus`에서 확인한다.

인프라만 실행하려면 다음 명령을 사용한다.

```bash
docker compose up -d --wait mysql kafka
```

종료하려면 다음 명령을 사용한다.

```bash
docker compose down
```

볼륨까지 초기화해야 할 때만 명시적으로 `docker compose down -v`를 사용한다.

## Fixture 파이프라인 실행

```bash
COMPANY_ID=$(curl --silent --request POST http://localhost:8080/api/admin/companies \
  --header 'Content-Type: application/json' \
  --data '{"name":"Fixture Company"}' | jq -r '.id')

SOURCE_ID=$(curl --silent --request POST http://localhost:8080/api/admin/job-sources \
  --header 'Content-Type: application/json' \
  --data "{\"companyId\":${COMPANY_ID},\"sourceType\":\"FIXTURE\",\"externalCompanyKey\":\"fixture-company\",\"configuration\":{\"fixture\":\"fixtures/openai-jobs.json\"},\"crawlIntervalSeconds\":3600}" \
  | jq -r '.id')

curl --silent --request POST \
  "http://localhost:8080/api/admin/job-sources/${SOURCE_ID}/crawl" | jq

curl --silent http://localhost:8080/api/admin/crawl-runs | jq
curl --silent http://localhost:8080/api/postings | jq
```

출처 생성 직후에는 Scheduler가 먼저 실행할 수 있으므로 수동 실행 결과가 generation 2 이상일 수 있다. generation은 출처별 단조 증가하며 낮은 generation 결과는 최신 상태를 덮어쓰지 않는다.

## 주요 API

| Method | Path | 역할 |
|---|---|---|
| `POST` | `/api/admin/companies` | 기업 등록 |
| `GET` | `/api/admin/companies` | 기업 목록 |
| `POST` | `/api/admin/job-sources` | 수집 출처 등록 |
| `GET` | `/api/admin/job-sources` | 출처와 generation 상태 조회 |
| `POST` | `/api/admin/job-sources/{id}/crawl` | Scheduler와 같은 경로로 수동 수집 요청 |
| `GET` | `/api/admin/crawl-runs` | CrawlRun과 staging 개수 조회 |
| `GET` | `/api/postings` | canonical 공고 조회 |

모든 HTTP 응답은 `X-Correlation-Id`를 반환한다. 잘못된 요청과 충돌은 공통 `ApiError` 형식으로 응답한다.

## 빌드와 테스트

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
  ./gradlew clean test --no-daemon
```

테스트는 순수 도메인 규칙, MySQL 영속성·동시성, Kafka relay와 중복 전달, API 계약을 포함한다. Docker가 없으면 Testcontainers 테스트는 건너뛴다.

## 현재 검증된 범위와 제한

- Fixture 2건을 전체 Compose 파이프라인으로 처리하고 같은 결과를 다시 실행해도 canonical 공고가 2건, `postingVersion=1`로 유지되는 것을 검증했다.
- 여러 Scheduler의 동시 선점, Outbox 동시 claim, Kafka 중복 전달, generation 역전, FULL/PARTIAL missing·종료·재오픈 규칙을 자동 테스트한다.
- 수집 결과 본문은 MySQL staging에 저장하고 Kafka 완료 이벤트에는 `crawlRunId`와 집계 메타데이터만 넣는다.
- 현재 관리 API에는 인증이 없다. Identity와 관리자 권한을 추가하기 전에는 외부 네트워크에 노출하면 안 된다.
- 실제 기업 API/RSS/HTML 어댑터, 사용자 관심 조건, 알림함·외부 발송, 검색·분석, Redis, DLQ는 후속 구현 범위다. 전체 설계의 최종 완료 조건은 아직 충족하지 않았다.
