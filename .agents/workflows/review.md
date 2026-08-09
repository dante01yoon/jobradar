# 코드 리뷰 워크플로

## 1. 리뷰 경계 확인

- 요청된 branch, commit 또는 diff 범위를 확정한다.
- 작업 트리의 사용자 변경과 리뷰 대상을 구분한다.
- 읽기 전용 리뷰에서는 파일 수정, commit, push, PR comment 작성 또는 외부 상태 변경을 하지 않는다.
- 설계서나 PR 설명이 아니라 실제 diff와 테스트를 근거로 판단한다.

## 2. 이전 동작과 새 동작

각 변경에 대해 다음 상태를 비교한다.

- 정상 입력
- 중복 입력
- 늦거나 역전된 입력
- 부분 실패와 timeout
- retry와 재시작
- 권한 없음과 잘못된 입력
- 의존 서비스 장애

새 코드 경로만 읽지 말고 제거되거나 우회된 기존 보호 장치를 찾는다.

## 3. 아키텍처 리뷰

- 책임이 [`../context/project-map.md`](../context/project-map.md)의 경계에 놓였는가?
- domain module이 application 또는 기술 client에 역으로 의존하지 않는가?
- 외부 payload나 SDK type이 내부 공개 계약으로 새지 않는가?
- MySQL 원본과 Redis·Elasticsearch projection의 역할이 뒤바뀌지 않았는가?
- 새로운 cross-module 의존을 architecture test가 감지하는가?

## 4. 데이터와 메시징 리뷰

[`../checklists/data-messaging.md`](../checklists/data-messaging.md)를 사용한다.

- transaction과 Outbox 기록이 원자적인가?
- producer·consumer 중복에 안전한가?
- generation·version ordering이 모든 consumer에 적용되는가?
- lease 만료, worker crash와 재선점이 안전한가?
- migration이 append-only이고 기존 데이터와 호환되는가?
- DLQ 저장과 replay가 원인을 보존하는가?

## 5. 보안 리뷰

인증, API, 외부 입력, 사용자 데이터 또는 알림 channel 변경에는 [`../checklists/security.md`](../checklists/security.md)를 사용한다.

- 인증과 역할 검사가 모든 진입 경로에 적용되는가?
- cookie·Origin·CSRF·CORS 조합이 브라우저 계약과 맞는가?
- secret·개인정보가 log, metric, exception 또는 response에 노출되는가?
- 암호화 key rotation과 기존 ciphertext 호환성을 고려했는가?
- SSRF·XXE·path traversal·payload 크기 제한이 우회되는가?

## 6. 테스트 리뷰

- 테스트가 변경 전 실패하고 변경 후 통과할 수 있는가?
- mock 때문에 transaction, SQL, broker 또는 filter 동작을 놓치지 않는가?
- happy path뿐 아니라 중복, 역전, timeout과 결과 불명 상태가 포함되는가?
- 실제 외부 서비스 검증과 결정적인 자동 테스트가 분리되는가?
- test 이름과 assertion이 계약을 설명하는가?

## 7. 배포와 운영 리뷰

- migration 순서와 rollback 전략이 있는가?
- 새 설정의 안전한 기본값과 `.env.example`이 있는가?
- metric, health와 log로 실패를 구분할 수 있는가?
- 재색인, DLQ replay 또는 backup 복구 절차가 바뀌는가?
- 성능 결과가 실제 측정 조건보다 과장되지 않았는가?

## 8. 리뷰 결과 형식

finding은 심각도가 높은 순서로 작성한다.

각 finding에 포함할 내용:

1. 영향받는 동작과 심각도
2. 재현 가능한 상태 또는 입력
3. 근거가 되는 파일과 위치
4. 현재 코드가 실패하는 이유
5. 기대 계약 또는 수정 방향

문제가 없으면 확인한 범위와 남은 테스트 공백을 함께 보고한다. 스타일 선호를 결함처럼 표현하지 않는다.
