# JobRadar 도구 중립 에이전트 운영 가이드 설계

작성일: 2026-08-09  
상태: 승인된 설계

## 1. 목적

JobRadar 저장소에서 사람과 여러 AI 개발 도구가 같은 아키텍처 경계, 안전 규칙과 검증 절차를 사용하도록 루트 `AGENTS.md`와 `.agents/` 운영 파일을 제공한다. 특정 제품의 프롬프트 문법에 의존하지 않고 Markdown, Bash와 저장소의 기존 Gradle·Docker Compose 명령만 사용한다.

이 운영 가이드는 제품 설계나 Runbook을 복제하지 않는다. 에이전트가 작업을 시작할 때 어떤 원본 문서를 읽고, 변경 종류에 따라 무엇을 확인하며, 어떤 증거를 남겨야 하는지를 연결하는 역할을 한다.

## 2. 목표

- 모든 작업의 공통 진입점을 루트 `AGENTS.md` 하나로 제공한다.
- 애플리케이션, 도메인 모듈, 어댑터와 플랫폼 모듈의 책임 경계를 빠르게 찾을 수 있게 한다.
- 기능 변경, 리뷰와 릴리스 검증 절차를 재사용 가능한 워크플로로 분리한다.
- 인증·암호화·개인정보, MySQL migration, Kafka·Outbox 멱등성, Elasticsearch version ordering과 외부 알림의 불명 결과를 명시적인 고위험 경계로 다룬다.
- macOS와 Linux에서 동일한 검증 스크립트를 실행할 수 있게 한다.
- 검증 결과와 미검증 항목을 일관된 형식으로 인계한다.

## 3. 비목표

- Codex, Claude, Cursor 등 특정 AI 도구 전용 설정 파일을 만들지 않는다.
- 가상의 backend, security, ops 같은 에이전트 페르소나를 정의하지 않는다.
- 기존 설계서, README, 운영 Runbook 또는 릴리스 검증 기록의 내용을 복사해 별도 진실 공급원을 만들지 않는다.
- 검증 스크립트가 서비스를 배포하거나 Docker volume, database, index 또는 사용자 데이터를 삭제하지 않는다.
- 실제 인터넷, SMTP, Discord 또는 외부 기업 채용 API를 기본 검증에서 호출하지 않는다.

## 4. 기준 문서와 우선순위

에이전트는 작업 범위에 따라 다음 원본을 직접 연다.

1. 제품·분산 시스템 설계: `2026-08-08-jobradar-design.md`
2. 현재 실행·API·테스트 명령: `README.md`
3. 장애 대응·DLQ·재색인·백업: `docs/runbooks/operations.md`
4. 검증된 현재 상태와 외부 미검증 항목: `docs/verification/2026-08-09-release-verification.md`
5. 성능 조건과 재현 절차: `docs/performance/2026-08-09-performance-report.md`

사용자의 현재 지시가 가장 우선한다. 그다음에는 작업 대상 경로에서 가장 가까운 `AGENTS.md`를 적용하고, 제품 동작은 위 기준 문서와 실행 가능한 테스트를 따른다. 문서와 코드가 충돌하면 추측으로 한쪽을 선택하지 않고 차이를 작업 결과에 기록한 뒤 관련 테스트와 현재 코드 계약으로 사실을 확인한다.

## 5. 파일 구조

```text
AGENTS.md
.agents/
├── README.md
├── context/
│   └── project-map.md
├── workflows/
│   ├── change.md
│   ├── review.md
│   └── release.md
├── checklists/
│   ├── security.md
│   └── data-messaging.md
├── scripts/
│   ├── verify-fast.sh
│   └── verify-full.sh
└── templates/
    ├── task-plan.md
    └── handoff.md
```

## 6. 파일별 책임

### `AGENTS.md`

저장소 전체에 적용되는 짧은 최상위 계약이다.

- 프로젝트 목적과 기준 문서 링크
- Java 21, Gradle Wrapper와 Docker Compose 사용 원칙
- `applications`, `modules`, `adapters`, `platform`, `tests`의 의존 방향
- 변경 전 확인, 최소 검증, 완료 보고 규칙
- 비밀값 출력·추적, 파괴적 명령, migration 수정, 이벤트 payload 확대 같은 금지 사항
- 변경 종류별 `.agents` 문서 연결

상세 체크리스트를 모두 포함하지 않고 탐색과 강제 규칙에 집중한다.

### `.agents/README.md`

각 파일을 언제 읽어야 하는지 설명하는 색인이다. 처음 온 사람도 작업 유형에 맞는 context, workflow, checklist와 template을 한 번에 선택할 수 있어야 한다.

### `.agents/context/project-map.md`

모듈 목록 자체보다 책임과 의존 방향을 설명한다.

- 8개 실행 애플리케이션의 역할
- 순수 도메인에 가까운 `modules/*`
- 외부 입력을 변환하는 `adapters/*`
- MySQL, Kafka, Redis와 관측성을 연결하는 `platform/*`
- architecture와 integration 검증 모듈
- MySQL canonical source of truth, Kafka reference event, Redis cache/rate-limit, Elasticsearch projection의 데이터 소유권

### `.agents/workflows/change.md`

기능 추가와 버그 수정의 공통 순서를 정의한다.

1. 사용자 요구와 영향을 받는 기준 문서를 확인한다.
2. 변경할 모듈과 외부 계약을 명시한다.
3. 실패를 재현하거나 먼저 검증할 테스트를 정한다.
4. 가장 작은 경계 안에서 구현한다.
5. 관련 테스트 후 공통 검증을 실행한다.
6. 문서·migration·운영 절차 영향을 확인한다.
7. 검증 증거와 남은 외부 확인을 인계한다.

### `.agents/workflows/review.md`

리뷰는 단순 스타일 검사가 아니라 이전 동작과 새 동작의 차이를 검증한다.

- 요청 범위와 diff 경계
- 모듈 의존 방향과 공개 계약 변화
- 데이터 정합성, 동시성, 멱등성, retry와 ordering
- 인증·인가·암호화·오류 응답
- 테스트가 실제 실패 모드를 재현하는지 여부
- 배포·migration·관측·rollback 가능성

읽기 전용 리뷰에서는 파일 수정, commit, push 또는 외부 시스템 변경을 하지 않는다.

### `.agents/workflows/release.md`

릴리스 가능 상태를 코드, 환경과 외부 의존성으로 나눠 확인한다.

- 전체 자동 테스트
- Compose 구성 파싱
- Flyway migration과 애플리케이션 context
- API readiness, Prometheus target과 검색 alias
- 실제 자격 증명이 필요한 SMTP·Discord 검증 분리
- 성능 결과를 운영 SLO로 과장하지 않는 보고 규칙

### `.agents/checklists/security.md`

다음 변경에서 반드시 사용하는 체크리스트다.

- JWT, refresh rotation, cookie, Origin·CSRF와 CORS
- 관리자 권한과 bootstrap 계정
- AES-GCM으로 보호되는 Discord webhook
- 비밀번호, token, webhook, 개인정보의 로그·오류·Git 노출
- SSRF, XXE, path traversal과 외부 입력 크기 제한
- 실제 비밀값 없이도 실패 경로를 검증하는 테스트

### `.agents/checklists/data-messaging.md`

다음 불변식을 점검한다.

- MySQL이 canonical 원본이다.
- Kafka에는 큰 수집 본문이 아니라 batch 또는 aggregate reference를 보낸다.
- Outbox publish와 consumer 처리는 at-least-once 중복을 견딘다.
- `crawlGeneration`과 `postingVersion`의 역전된 이벤트가 최신 상태를 덮지 않는다.
- migration은 새 파일로 추가하고 이미 적용된 migration을 수정하지 않는다.
- Redis cache는 fail-open, 외부 source rate limiter는 fail-closed다.
- 외부 알림의 불명 결과는 `UNKNOWN`으로 남기고 자동 중복 발송하지 않는다.
- DLQ replay는 동일 event ID에 대해 안전해야 한다.

### `.agents/templates/task-plan.md`

작업 계획에 다음 필드를 제공한다.

- 목표와 관찰 가능한 완료 조건
- 영향 모듈과 기준 문서
- 계약·migration·이벤트 변화
- 구현 순서
- 테스트와 수동 검증
- 위험, rollback과 외부 미검증 항목

### `.agents/templates/handoff.md`

완료 보고에 다음 필드를 제공한다.

- 결과 요약
- 변경 파일과 동작
- 실행한 명령과 결과
- 실행하지 못한 검증과 이유
- migration·배포·운영 주의점
- 현재 작업 트리와 commit 상태

## 7. 검증 스크립트 계약

두 스크립트는 `/usr/bin/env bash`와 `set -Eeuo pipefail`을 사용하고 자신의 위치와 관계없이 저장소 루트를 계산한다. 명령을 시작하기 전에 검사 이름을 출력하되 환경 변수 값과 비밀값은 출력하지 않는다. 첫 실패의 명령과 해결 방향을 짧게 출력하고 0이 아닌 상태로 종료한다.

### `verify-fast.sh`

작은 변경 후 반복 실행하는 비파괴적 증분 검증이다.

1. Git 저장소와 Gradle Wrapper 존재 확인
2. 사용할 Java가 major version 21인지 확인
3. macOS에서 현재 Java가 21이 아니면 `/usr/libexec/java_home -v 21`로 탐색
4. `git diff --check`와 `git diff --cached --check`
5. `./gradlew test --no-daemon --max-workers="${VERIFY_MAX_WORKERS:-1}"`

Gradle build cache를 보존하므로 변경이 적으면 기존 결과를 재사용한다. `VERIFY_MAX_WORKERS`는 양의 정수만 허용한다.

### `verify-full.sh`

commit 또는 인계 전 실행하는 재현 가능한 전체 검증이다.

1. `verify-fast.sh`와 같은 저장소·Java·입력 검증
2. `./gradlew clean test --no-daemon --max-workers="${VERIFY_MAX_WORKERS:-1}"`
3. `docker compose version` 확인
4. `.env`의 내용을 출력하지 않고 전체 profile의 `docker compose ... config --quiet`
5. Git이 추적하는 파일을 대상으로 대표적인 private key와 access-token 패턴 검사
6. staged·unstaged 변경에 대한 `git diff --check`와 `git diff --cached --check`
7. 최종 `git status --short`를 정보로 출력

dirty working tree는 구현 중 정상 상태이므로 그것만으로 실패시키지 않는다. 단, 형식 오류와 추적된 비밀 패턴은 실패한다. Compose 서비스를 시작하거나 중지하지 않으며 volume과 데이터를 변경하지 않는다.

### Live 테스트 경계

`LIVE_SOURCE_TESTS`, `LIVE_ELASTICSEARCH_TESTS`, `LIVE_REDIS_TESTS`는 네트워크와 로컬 서비스 상태에 의존하므로 두 스크립트의 기본 실행에서 제외한다. 실행 조건과 명령은 `README.md`를 단일 기준으로 사용하며, 실행하지 않았으면 handoff에 명시한다.

## 8. 오류 처리와 안전성

- JDK 21을 찾지 못하면 감지한 Java version과 설치·선택 필요성을 출력하고 중단한다.
- Docker Compose 또는 `.env`가 없으면 full 검증이 필요한 선행 조건을 출력하고 중단한다.
- secret 검사는 의심 파일 경로만 출력하고 일치한 비밀 문자열은 출력하지 않는다.
- 스크립트는 `eval`, 원격 script 실행, `sudo`, `rm`, volume 삭제, database drop 또는 index 삭제를 사용하지 않는다.
- 외부 시스템에 요청하거나 메시지를 발송하지 않는다.
- 실패 후에도 기존 컨테이너와 데이터 상태를 변경하지 않는다.

## 9. 유지보수 원칙

- 모듈, 검증 명령 또는 기준 문서 경로가 바뀌면 같은 변경에서 관련 `.agents` 문서를 갱신한다.
- 동일 규칙을 여러 파일에 반복하지 않고 `AGENTS.md`에서 세부 문서로 연결한다.
- 체크리스트는 실제 회귀 위험과 연결된 항목만 유지한다.
- 새로운 도구 전용 설정이 필요해도 이 도구 중립 계약을 대체하지 않고 adapter 역할만 하게 한다.
- 실행 결과나 시점 의존 상태를 영구 규칙에 기록하지 않는다. 그런 증거는 `docs/verification/`에 남긴다.

## 10. 검증 계획

구현 후 다음을 확인한다.

1. 모든 Markdown 내부 링크와 참조 경로가 존재한다.
2. `bash -n .agents/scripts/verify-fast.sh .agents/scripts/verify-full.sh`가 통과한다.
3. 임시 PATH의 가짜 Java를 이용한 검증으로 Java 21 허용과 다른 major version 거부를 확인한다.
4. 잘못된 `VERIFY_MAX_WORKERS`가 Gradle 실행 전에 거부되는지 확인한다.
5. `verify-fast.sh`가 현재 저장소에서 통과한다.
6. `verify-full.sh`가 secret 값을 출력하지 않고 자동 테스트와 Compose 구성 검사를 통과한다.
7. 추적 파일에 테스트용 private-key marker를 둔 격리 fixture에서 full 검증이 문자열을 노출하지 않고 파일 경로만 보고하는지 확인한다.
8. 스크립트 실행 전후 Docker 컨테이너와 volume 목록이 변하지 않는지 확인한다.

## 11. 인수 조건

- 루트 `AGENTS.md`만 읽어도 프로젝트 기준 문서, 금지 사항과 다음에 읽을 `.agents` 파일을 찾을 수 있다.
- 각 `.agents` 파일은 하나의 명확한 책임만 가진다.
- JobRadar의 보안, 데이터 소유권, 멱등성, 순서 보장과 외부 알림 불명 결과가 체크리스트에 포함된다.
- 두 검증 스크립트는 macOS와 Linux에서 비파괴적으로 동작한다.
- 기본 검증은 실제 외부 API, SMTP 또는 Discord를 호출하지 않는다.
- full 검증은 JDK, 전체 테스트, Compose 구성, diff 형식과 추적된 secret 패턴을 검사한다.
- 결과 보고는 실행한 검증과 실행하지 못한 외부 검증을 구분한다.
- 문서와 스크립트는 특정 AI 제품 이름이나 전용 문법 없이 사용할 수 있다.
