# JobRadar 저장소 작업 규칙

## 적용 범위

이 파일은 저장소 전체에 적용되는 도구 중립 작업 계약이다. 더 하위 경로에 `AGENTS.md`가 추가되면 해당 경로에서는 가장 가까운 파일을 함께 적용한다. 사용자의 현재 지시가 항상 우선한다.

## 먼저 읽을 기준 문서

작업을 시작하기 전에 범위에 맞는 원본을 직접 연다.

- 제품·분산 시스템 설계: [`2026-08-08-jobradar-design.md`](2026-08-08-jobradar-design.md)
- 실행·API·테스트 명령: [`README.md`](README.md)
- 장애·DLQ·재색인·백업: [`docs/runbooks/operations.md`](docs/runbooks/operations.md)
- 현재 검증 상태: [`docs/verification/2026-08-09-release-verification.md`](docs/verification/2026-08-09-release-verification.md)
- 성능 조건과 재현: [`docs/performance/2026-08-09-performance-report.md`](docs/performance/2026-08-09-performance-report.md)
- 에이전트 문서 색인: [`.agents/README.md`](.agents/README.md)

문서와 코드가 충돌하면 추측하지 않는다. 관련 테스트와 현재 코드 계약을 확인하고 차이를 결과에 기록한다.

## 저장소 경계

- `applications/*`: 독립적으로 실행되는 Spring Boot 진입점과 wiring
- `modules/*`: 도메인 규칙과 use case
- `adapters/*`: 외부 source 입력을 내부 수집 계약으로 변환
- `platform/*`: MySQL, Kafka, Redis와 관측성 기술 연결
- `tests/*`: 모듈 경계와 여러 구성 요소를 잇는 계약 검증

`modules`가 `applications`에 의존하게 만들지 않는다. 외부 SDK·HTTP·파일 형식은 adapter 뒤에 둔다. 구체적인 지도는 [`.agents/context/project-map.md`](.agents/context/project-map.md)를 따른다.

## 작업 전 규칙

1. `git status --short`로 기존 변경을 확인하고 사용자 변경을 보존한다.
2. 요청이 설명·진단·리뷰인지 구현인지 구분한다. 읽기 전용 요청은 파일이나 외부 상태를 수정하지 않는다.
3. 영향받는 모듈, API, migration, event와 운영 문서를 먼저 식별한다.
4. 버그 수정은 가능한 경우 실패 재현 테스트부터 만든다.
5. 범위를 벗어난 리팩터링을 섞지 않는다.

## 변경 불변식

- Java 21과 저장소의 `./gradlew`만 사용한다.
- MySQL이 canonical source of truth다. Redis와 Elasticsearch를 원본처럼 취급하지 않는다.
- Kafka에는 큰 수집 본문 대신 batch 또는 aggregate reference를 보낸다.
- Outbox publish와 consumer는 at-least-once 중복을 견뎌야 한다.
- `crawlGeneration`과 `postingVersion`이 낮은 이벤트가 최신 상태를 덮지 못하게 한다.
- Flyway migration은 새 파일로 추가한다. 적용된 migration을 수정하거나 순서를 바꾸지 않는다.
- Redis 조회 cache는 fail-open, 외부 source rate limiter는 fail-closed 정책을 보존한다.
- 외부 알림 결과를 확정할 수 없으면 `UNKNOWN`으로 남기고 자동 재발송하지 않는다.
- DLQ replay는 동일 event ID에 대해 멱등이어야 한다.

데이터·이벤트 변경에는 [`.agents/checklists/data-messaging.md`](.agents/checklists/data-messaging.md)를 사용한다.

## 보안과 안전

- `.env`, token, 비밀번호, Discord webhook, SMTP 자격 증명, 암호화 키와 개인정보를 출력하거나 Git에 추가하지 않는다.
- 오류 메시지와 테스트 fixture에도 실제 비밀값을 사용하지 않는다.
- 인증·cookie·CSRF·CORS·관리자 권한·암호화·외부 입력 변경에는 [`.agents/checklists/security.md`](.agents/checklists/security.md)를 사용한다.
- 요청 없이 `down -v`, volume prune, database drop, index 삭제, backup 덮어쓰기 같은 파괴적 동작을 실행하지 않는다.
- 실제 외부 API, SMTP, Discord와 live 테스트는 명시적으로 요청되거나 해당 검증이 승인된 경우에만 실행한다.
- 운영 상태를 주장하기 전에 현재 health, migration, alias와 target을 다시 확인한다.

## 작업 유형별 절차

- 기능·수정: [`.agents/workflows/change.md`](.agents/workflows/change.md)
- 코드 리뷰: [`.agents/workflows/review.md`](.agents/workflows/review.md)
- 릴리스 준비: [`.agents/workflows/release.md`](.agents/workflows/release.md)
- 계획 작성: [`.agents/templates/task-plan.md`](.agents/templates/task-plan.md)
- 결과 인계: [`.agents/templates/handoff.md`](.agents/templates/handoff.md)

## 검증 기준

가장 작은 관련 테스트부터 실행하고 변경 위험에 맞춰 범위를 넓힌다.

- 문서만 변경: 링크·명령·`git diff --check`
- 일반 코드 변경: 관련 모듈 테스트 후 `.agents/scripts/verify-fast.sh`
- migration, 보안, Kafka, Outbox, 검색 ordering 또는 넓은 wiring 변경: `.agents/scripts/verify-full.sh`
- 릴리스 주장: full 검증과 현재 Compose·API·관측 상태의 별도 확인

`verify-fast.sh`와 `verify-full.sh`는 외부 live 테스트를 실행하지 않는다. live 테스트 명령은 `README.md`를 따른다.

## 완료 보고

- 먼저 사용자에게 보이는 결과를 설명한다.
- 변경한 파일과 중요한 계약 변화를 요약한다.
- 실행한 명령과 pass/fail 결과를 구분한다.
- 실행하지 못한 live·외부 검증과 이유를 명시한다.
- migration, 배포, rollback 또는 비밀값 준비가 필요하면 별도 표시한다.
- 현재 작업 트리와 commit 상태를 정확히 보고한다.

검증되지 않은 상태를 완료로 표현하지 않는다.
