# JobRadar 에이전트 운영 문서

이 디렉터리는 특정 AI 제품에 종속되지 않는 저장소 작업 안내서다. 자동 진입점은 루트 [`AGENTS.md`](../AGENTS.md)이며, 여기서는 작업 유형에 필요한 세부 문서만 선택한다.

## 빠른 탐색

| 하려는 작업 | 먼저 읽을 파일 |
|---|---|
| 저장소 구조 파악 | [`context/project-map.md`](context/project-map.md) |
| 기능 추가·버그 수정 | [`workflows/change.md`](workflows/change.md) |
| 코드 리뷰 | [`workflows/review.md`](workflows/review.md) |
| 릴리스 준비 | [`workflows/release.md`](workflows/release.md) |
| 인증·인가·암호화 변경 | [`checklists/security.md`](checklists/security.md) |
| DB·Kafka·Outbox·검색 변경 | [`checklists/data-messaging.md`](checklists/data-messaging.md) |
| 구현 계획 작성 | [`templates/task-plan.md`](templates/task-plan.md) |
| 결과 인계 | [`templates/handoff.md`](templates/handoff.md) |

## 공통 검증

작은 변경의 증분 검증:

```bash
.agents/scripts/verify-fast.sh
```

commit 또는 인계 전 전체 검증:

```bash
.agents/scripts/verify-full.sh
```

두 스크립트는 `VERIFY_MAX_WORKERS`의 양의 정수 값을 지원하며 기본값은 1이다.

```bash
VERIFY_MAX_WORKERS=2 .agents/scripts/verify-fast.sh
```

스크립트는 실제 외부 source, SMTP, Discord 또는 opt-in live 테스트를 호출하지 않는다. 해당 명령은 [`README.md`](../README.md)의 "빌드와 테스트"를 따른다.

## 문서 책임

- 이 디렉터리는 작업 방법과 점검 질문만 소유한다.
- 제품 동작은 [`2026-08-08-jobradar-design.md`](../2026-08-08-jobradar-design.md)가 설명한다.
- 실행 명령과 API는 [`README.md`](../README.md)가 설명한다.
- 장애 복구는 [`docs/runbooks/operations.md`](../docs/runbooks/operations.md)가 설명한다.
- 실행 증거는 `docs/verification/`에 기록한다.

동일 내용을 복사하지 말고 권위 있는 원본에 연결한다. 모듈이나 검증 명령이 바뀌면 관련 운영 문서도 같은 변경에서 갱신한다.
