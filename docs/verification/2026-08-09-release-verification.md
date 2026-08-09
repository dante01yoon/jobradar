# JobRadar 릴리스 검증 기록

검증일: 2026-08-09 (America/New_York)

## 결론

설계의 MVP 인수 조건을 코드, 자동 테스트, live adapter 테스트와 전체 Docker Compose E2E로 검증했다. 로컬 핵심 스택 14개 서비스와 선택형 Kibana가 모두 healthy 상태로 기동했으며 관리자 인증부터 관심 조건, HTML 수집, MySQL staging/canonical 처리, Kafka 소비, 내부 알림함, Elasticsearch 검색까지 연결됐다. 8GiB 이하 Docker Desktop에서도 재빌드 중 Elasticsearch가 메모리 경쟁으로 종료되지 않도록 Kibana는 핵심 스택 이후 시작하는 별도 `search-ui` 프로필로 분리했다.

실제 SMTP와 Discord 계정은 제공되지 않아 외부 수신 성공 자체는 실행하지 않았다. 공급자 결과 분류, retry lease, `UNKNOWN` 비자동 재발송 규칙은 자동 테스트와 영속성 테스트로 검증했다. 이 항목은 배포 환경의 실제 자격 증명으로 별도 smoke test가 필요하다.

## 실행 결과

### 자동 테스트

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
  ./gradlew clean test --no-daemon --max-workers=1
```

- 결과: `BUILD SUCCESSFUL`
- 고유 테스트: 111개
- 기본 실행: 107개 실행·통과, live opt-in 4개 skip
- 별도 live 실행: 공식 source 1개, Elasticsearch 1개, Redis 2개 모두 실행·통과
- MySQL foundation 31개, API 11개와 collector·scheduler 실행 context smoke test 모두 통과

Live 검증 대상:

- Ashby `openai`
- Ashby `linear`
- Greenhouse `cloudflare`
- Elasticsearch 9.4.2 + Nori, external version, alias 재색인
- Redis 8.8.1 cache TTL과 원자적 token bucket

### 전체 Compose

```bash
docker compose --profile apps --profile search --profile observability \
  up -d --build --wait
```

- 결과: 핵심 스택 exit code 0, 이후 선택형 Kibana exit code 0
- 핵심 healthy: MySQL, Kafka, Redis, Elasticsearch, API, scheduler, collector, processor, outbox relay, notification, search, analytics, Prometheus, Grafana
- 선택형 healthy: Kibana
- 추가 stress 검증: `search-ui`까지 포함한 15개 전체를 단일 `up -d --build --wait`로 재생성해 exit code 0, 100초 후에도 Elasticsearch·Kibana `healthy`와 `OOMKilled=false`
- Prometheus active target 8개가 모두 `up`
- API readiness `UP`, Kibana `available`, Grafana database `ok`
- Flyway V1–V11 모두 성공

로컬 Compose의 8개 Java 프로세스는 각각 512MiB 상한, 192MiB heap, Serial GC와 128MiB metaspace 상한을 적용했다. 이미지 기본값은 cgroup 비율을 사용해 운영 자원에 맞게 확장된다. Kafka는 1GiB 상한과 512MiB heap, Elasticsearch는 1.5GiB 상한/512MiB heap, Kibana는 1GiB 상한/640MiB V8 heap으로 기동을 확인했다. 개발 환경에서 사용하지 않는 Elasticsearch ML과 GeoIP downloader를 비활성화하고, 핵심 스택과 선택형 검색 UI를 단계적으로 시작해 이미지 재빌드 순간의 메모리 경합을 피한다.

### 실제 비동기 E2E

`admin@jobradar.local` bootstrap 관리자로 로그인한 뒤 새 기업, 전체 조건 관심 구독과 `fixtures/wanted-jobs.html` 출처를 등록했다. 같은 FULL 수집을 세 번 처리하고 consumer가 따라올 때까지 poll했다.

```text
processed_runs=3
canonical_postings=2
posting_versions=[1,1]
matching_inbox_alerts=2
elasticsearch_search_total=2
```

동일 결과를 반복해도 canonical 공고, 버전과 알림함이 늘지 않았다. Elasticsearch live 테스트가 검증용 index를 제거한 뒤에는 관리자 재색인을 실행해 MySQL 4건을 새 index로 복원하고 read/write alias와 검색 결과를 다시 확인했다.

## 인수 조건 매핑

| 인수 조건 | 검증 근거 | 상태 |
|---|---|---|
| 전체 인프라와 애플리케이션 기동 | 핵심 profile 14개 healthy, 선택형 Kibana healthy | 통과 |
| 공식 기업 3곳 실제 수집 | OpenAI·Linear·Cloudflare live adapter test | 통과 |
| 반복 수집 시 공고·알림 중복 없음 | 3회 E2E 후 공고 2, 버전 `[1,1]`, 알림 2 | 통과 |
| 여러 Scheduler의 중복 선점 방지 | MySQL concurrent scheduler lease test | 통과 |
| 빈도·관심 사용자에 따른 다음 주기 | priority policy와 MySQL signal integration test | 통과 |
| API·RSS·HTML 공통 계약 | adapter contract와 XXE/path traversal test | 통과 |
| Kafka에는 batch reference만 포함 | staging finalization·event payload integration test | 통과 |
| generation 역전 방지 | higher generation 선적용 integration test | 통과 |
| canonical 통합과 다중 출처 상태 | identity fingerprint·missing/partial/reopen integration test | 통과 |
| 버전 순서 검색·통계·알림 | external version live test와 consumer integration test | 통과 |
| 내부 알림함 exactly-once | DB unique key test와 실제 3회 E2E | 통과 |
| 외부 발송 불명 결과 `UNKNOWN` | delivery 상태·lease·재시도 테스트 | 통과, 실제 자격 증명 smoke test 필요 |
| Kafka/Redis/MySQL/ES 장애 후 복구 | Outbox/DLQ tests, Redis live, MySQL rollback tests, ES 삭제 후 재색인 | 통과 |
| 성능 목표와 조건 기록 | 100만 공고 성능 보고서와 재현 스크립트 | 통과 |
| 비밀값·개인정보 비노출 | Git ignore, 오류 응답·암호화 channel 통합 테스트, tracked-file scan | 통과 |
| 핵심 기능별 재현 절차 | README, 운영 Runbook, 자동/live 테스트 명령 | 통과 |

## 성능 요약

100만 공고 로컬 측정에서 목표인 검색 p95 300ms 이하와 일반 조회 p95 200ms 이하를 만족했다.

| 경로 | p95 |
|---|---:|
| Elasticsearch cache miss | 48.082ms |
| Elasticsearch Redis cache hit | 3.451ms |
| MySQL cursor 목록 | 7.842ms |
| MySQL 단건 조회 | 7.563ms |

상세 환경, 데이터 생성 시간, MySQL 실행 계획 전후와 재현 절차는 [성능 보고서](../performance/2026-08-09-performance-report.md)에 있다. 이 값은 로컬 개발 장비 결과이며 운영 SLO가 아니다.

## 배포 전 외부 확인

- 실제 SMTP 계정으로 수신·인증 실패·timeout smoke test
- 실제 Discord webhook으로 2xx·429·timeout smoke test
- 운영 secret manager의 JWT·AES·SMTP·Grafana 값과 HTTPS ingress
- 운영 Elasticsearch node·replica·snapshot 정책과 MySQL backup 보존 주기
