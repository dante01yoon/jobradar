# 릴리스 준비 워크플로

## 1. 릴리스 범위 고정

- 포함할 commit과 배포 대상 application을 확인한다.
- migration, event, 환경 변수, 검색 index와 운영 절차 변화를 목록화한다.
- 코드 완료, 환경 준비, 외부 provider 준비와 실제 배포를 서로 다른 gate로 관리한다.

## 2. 저장소 검증

commit 또는 인계 전 다음을 실행한다.

```bash
.agents/scripts/verify-full.sh
```

기본 pass 조건:

- Java 21
- 전체 `clean test`
- 전체 Compose profile 구성 파싱
- staged·unstaged diff 형식
- 추적 파일 secret pattern

live source, Elasticsearch와 Redis 테스트는 `README.md`의 명령으로 별도 실행하고 결과를 분리해 기록한다.

## 3. Migration과 데이터

- Flyway 파일이 새 version으로 추가됐는가?
- 이미 적용된 migration checksum을 바꾸지 않았는가?
- 신규 column·index·constraint가 기존 row와 호환되는가?
- migration 도중 application version 혼재가 안전한가?
- backup과 restore 지점, rollback 또는 forward-fix 정책이 명확한가?

MySQL 데이터를 제거하거나 초기화해 migration 문제를 숨기지 않는다.

## 4. Compose와 애플리케이션 상태

실제 local smoke 또는 배포 검증이 범위에 포함될 때만 현재 상태를 확인한다.

- 모든 필수 container가 `healthy`
- API readiness가 `UP`
- Flyway history가 모두 success
- Prometheus의 8개 application target이 `up`
- Elasticsearch read/write alias가 같은 활성 index를 가리킴
- Kafka, Outbox와 consumer backlog가 감소함
- 최근 DLQ가 예상 범위임

Kibana는 선택형 `search-ui` profile이다. Docker Desktop memory가 제한적이면 핵심 stack 이후 시작한다.

## 5. 보안과 비밀값

- 운영 JWT·AES·SMTP·Grafana 값이 secret manager에 있는가?
- bootstrap 관리자 비밀번호가 상시 환경에 남아 있지 않은가?
- HTTPS ingress, allowed Origin과 secure cookie 조건이 일치하는가?
- Discord webhook ciphertext를 복호화할 key rotation 계획이 있는가?
- log와 error response에 credential이나 개인정보가 없는가?

실제 값을 command, ticket 또는 결과 보고에 붙이지 않는다.

## 6. 외부 provider gate

자동 테스트 통과가 실제 email·Discord 수신을 증명하지 않는다. 운영 자격 증명이 준비된 환경에서 다음을 별도로 확인한다.

- SMTP 성공·인증 실패·timeout
- Discord 2xx·429·timeout
- 결과 불명 시 `UNKNOWN` 유지와 비자동 재발송
- 공식 source API의 현재 schema와 rate limit

자격 증명이 없으면 실패가 아니라 명시적인 미검증 gate로 보고한다.

## 7. 관측과 rollback

- readiness, error rate, consumer lag, Outbox backlog, delivery 상태와 DLQ를 배포 전후 비교한다.
- schema와 event가 이전 application version과 호환되지 않으면 배포 순서를 명시한다.
- Elasticsearch는 MySQL 원본에서 alias reindex로 복원한다.
- Kafka·notification replay는 idempotency key를 보존한다.
- rollback이 데이터 손상을 만들면 application rollback 대신 forward-fix를 선택한다.

## 8. 릴리스 기록

[`../templates/handoff.md`](../templates/handoff.md)를 사용하고 다음을 추가한다.

- 배포한 commit과 application
- migration version
- 실행한 자동·live·smoke 검증
- 관측 결과와 확인 시각
- 외부 미검증 gate
- rollback 또는 forward-fix 조건

과거 검증 기록을 현재 상태처럼 재사용하지 않는다.
