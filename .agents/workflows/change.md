# 기능 추가와 버그 수정 워크플로

## 1. 요청과 완료 조건

- 사용자가 요구한 결과를 관찰 가능한 문장으로 다시 적는다.
- 설명·진단·리뷰 요청인지 실제 구현 요청인지 구분한다.
- 범위를 넓힐 수 있는 가정은 명시하고, 기존 코드와 문서로 확인 가능한 사항은 먼저 조사한다.
- 계획이 필요하면 [`../templates/task-plan.md`](../templates/task-plan.md)를 사용한다.

## 2. 영향 경계

[`../context/project-map.md`](../context/project-map.md)를 기준으로 다음을 식별한다.

- 변경할 application, module, adapter 또는 platform
- 공개 API와 인증·권한
- database table·index·Flyway migration
- Kafka topic·event schema·consumer
- Redis key·TTL·장애 정책
- Elasticsearch document·version·alias
- 알림 delivery·digest·외부 provider
- Runbook, README와 검증 기록 영향

한 작업에서 관련 없는 경계를 정리하지 않는다.

## 3. 실패와 계약을 먼저 고정

버그 수정은 가능한 경우 현재 실패를 재현한다. 기능 추가는 가장 작은 계약 테스트부터 작성한다.

- 순수 규칙: module test
- Spring wiring·보안 filter: application context 또는 HTTP integration test
- SQL·transaction·lease: MySQL Testcontainers test
- event·중복·ordering: Kafka/consumer integration test
- 외부 source: adapter contract와 안전성 test
- 검색·Redis 호환성: opt-in live test를 별도 분리

테스트가 통과하기만 하는 fixture보다 실제 실패 모드와 경계 조건을 우선한다.

## 4. 구현

- 기존 package, naming과 build convention을 따른다.
- 도메인 정책은 `modules`, 외부 형식 변환은 `adapters`, 기술 wiring은 `platform` 또는 `applications`에 둔다.
- event payload를 늘리기 전에 reference event로 해결할 수 있는지 확인한다.
- transaction 안에서 DB 상태와 Outbox를 함께 기록한다.
- retry는 중복과 결과 불명 상태를 고려한다.
- 설정값과 비밀값은 environment 또는 typed configuration으로 주입한다.
- 사용자 변경이 있는 dirty worktree에서는 해당 변경을 보존하고 겹치는 부분만 조심스럽게 편집한다.

고위험 변경에서는 다음 체크리스트를 함께 사용한다.

- 보안: [`../checklists/security.md`](../checklists/security.md)
- 데이터·메시징: [`../checklists/data-messaging.md`](../checklists/data-messaging.md)

## 5. 검증 확대

1. 가장 가까운 관련 테스트를 실행한다.
2. 영향받는 application context 또는 integration test를 실행한다.
3. `.agents/scripts/verify-fast.sh`를 실행한다.
4. migration, 보안, Kafka, Outbox, ordering 또는 넓은 wiring 변경이면 `.agents/scripts/verify-full.sh`를 실행한다.
5. 실제 외부 서비스 검증이 필요하면 `README.md`의 opt-in live 명령을 별도로 실행한다.

테스트 실패를 환경 문제로 단정하지 않는다. 실패한 assertion, log와 실제 계약을 먼저 확인한다.

## 6. 문서와 운영 영향

- 새 환경 변수: `.env.example`과 README
- API·실행 방법: README
- 장애 대응·재처리·backup: 운영 Runbook
- 측정된 검증 증거: `docs/verification/`
- 성능 조건 또는 재현 방법: `docs/performance/`

구현 상태와 문서 설계 상태를 분리한다. 코드와 테스트가 없으면 구현 완료라고 쓰지 않는다.

## 7. 인계

[`../templates/handoff.md`](../templates/handoff.md)를 사용해 다음을 보고한다.

- 사용자에게 보이는 결과
- 바뀐 계약과 파일
- 실행한 검증의 정확한 결과
- 실행하지 않은 live·외부 검증
- migration·배포·rollback 주의점
- Git 상태와 commit
