# JobRadar 도구 중립 에이전트 운영 가이드 구현 계획

작성일: 2026-08-09  
기준 설계: `docs/superpowers/specs/2026-08-09-agent-operating-guide-design.md`

## 1. 공통 구현 규칙

- 승인된 파일 구조만 생성하고 도구별 설정이나 에이전트 페르소나는 추가하지 않는다.
- 기존 README, 설계서, Runbook과 검증 기록은 링크로 참조하고 내용을 복제하지 않는다.
- 모든 shell script는 Bash, `set -Eeuo pipefail`, 저장소 루트 자동 탐색과 비파괴 동작을 사용한다.
- 실제 비밀값, `.env` 내용 또는 secret pattern의 일치 문자열을 출력하지 않는다.
- Gradle은 Wrapper와 Java 21만 사용한다.
- 기본 검증은 외부 API, SMTP, Discord와 live opt-in 테스트를 호출하지 않는다.
- 파일 편집은 `apply_patch`로 수행하고 실행 권한만 `chmod`로 설정한다.

## 2. 작업 1 — 진입점과 프로젝트 지도

### 생성 파일

- `AGENTS.md`
- `.agents/README.md`
- `.agents/context/project-map.md`

### 구현

1. `AGENTS.md`에 적용 범위, 기준 문서, 저장소 경계, 필수 안전 규칙, 최소 검증과 완료 보고 계약을 작성한다.
2. `.agents/README.md`를 작업 유형별 색인으로 구성한다.
3. `project-map.md`에 8개 application과 `modules`, `adapters`, `platform`, `tests`의 책임과 데이터 소유권을 기록한다.
4. 현재 `settings.gradle.kts`의 모듈 이름과 문서의 경로가 일치하는지 확인한다.

### 검증

```bash
test -f AGENTS.md
test -f .agents/README.md
test -f .agents/context/project-map.md
rg -n 'applications|modules|adapters|platform|tests' AGENTS.md .agents/context/project-map.md
```

## 3. 작업 2 — 변경·리뷰·릴리스 워크플로

### 생성 파일

- `.agents/workflows/change.md`
- `.agents/workflows/review.md`
- `.agents/workflows/release.md`

### 구현

1. `change.md`에 요구 확인, 영향 경계, 실패 재현, 최소 구현, 관련 테스트, 문서 영향과 handoff 순서를 작성한다.
2. `review.md`에 old/new behavior, 모듈 경계, 정합성·동시성·보안, 배포 가능성과 읽기 전용 리뷰 제한을 작성한다.
3. `release.md`에 자동 테스트, Compose, Flyway, readiness, observability, 검색 alias와 외부 자격 증명 분리 검증을 작성한다.
4. 각 워크플로가 관련 checklist와 template으로 연결되는지 확인한다.

### 검증

```bash
rg -n 'checklists|templates' .agents/workflows/*.md
rg -n 'migration|rollback|미검증|검증' .agents/workflows/*.md
```

## 4. 작업 3 — 고위험 체크리스트

### 생성 파일

- `.agents/checklists/security.md`
- `.agents/checklists/data-messaging.md`

### 구현

1. `security.md`에 인증, cookie·CSRF·CORS, 관리자 권한, AES-GCM, secret·개인정보, SSRF·XXE·path traversal과 보안 테스트를 작성한다.
2. `data-messaging.md`에 MySQL 원본, referential Kafka event, Outbox와 consumer 멱등성, generation/version ordering, append-only migration, Redis 장애 정책, `UNKNOWN`과 DLQ replay를 작성한다.
3. 체크리스트 항목은 확인 가능한 질문 또는 pass 조건으로 작성한다.

### 검증

```bash
rg -n 'JWT|CSRF|CORS|AES-GCM|SSRF|XXE' .agents/checklists/security.md
rg -n 'Outbox|crawlGeneration|postingVersion|UNKNOWN|DLQ' .agents/checklists/data-messaging.md
```

## 5. 작업 4 — 계획과 인계 템플릿

### 생성 파일

- `.agents/templates/task-plan.md`
- `.agents/templates/handoff.md`

### 구현

1. `task-plan.md`에 목표, 완료 조건, 영향 범위, 계약 변화, 순서, 검증, rollback과 외부 미검증 필드를 제공한다.
2. `handoff.md`에 결과, 변경 파일, 실행한 검증, 미실행 검증, 운영 주의점과 Git 상태 필드를 제공한다.
3. 템플릿에는 작성 시 제거해야 하는 안내 주석만 사용하고 `TODO`·`TBD` placeholder는 두지 않는다.

### 검증

```bash
rg -n '완료 조건|영향|검증|rollback' .agents/templates/task-plan.md
rg -n '실행한 검증|미실행|Git' .agents/templates/handoff.md
```

## 6. 작업 5 — 빠른 검증 스크립트

### 생성 파일

- `.agents/scripts/verify-fast.sh`

### 구현

1. script 위치를 기준으로 저장소 루트를 계산하고 이동한다.
2. Git 저장소와 executable Gradle Wrapper를 검사한다.
3. `VERIFY_MAX_WORKERS`를 기본값 1의 양의 정수로 검증한다.
4. 현재 `JAVA_HOME` 또는 PATH의 Java 21을 사용하고, macOS에서는 `/usr/libexec/java_home -v 21` fallback을 적용한다.
5. 감지된 Java major version이 21이 아니면 Gradle 전에 실패한다.
6. staged·unstaged `git diff --check`를 실행한다.
7. incremental `./gradlew test --no-daemon --max-workers=<값>`을 실행한다.
8. 실패 trap은 단계와 종료 코드만 표시하고 환경 변수 값은 출력하지 않는다.

### 검증

```bash
bash -n .agents/scripts/verify-fast.sh
VERIFY_MAX_WORKERS=0 .agents/scripts/verify-fast.sh
.agents/scripts/verify-fast.sh
```

두 번째 명령은 Gradle 실행 전에 0이 아닌 상태로 끝나야 한다.

## 7. 작업 6 — 전체 검증 스크립트

### 생성 파일

- `.agents/scripts/verify-full.sh`

### 구현

1. fast script와 같은 저장소·worker·Java 검증을 적용한다.
2. `./gradlew clean test --no-daemon --max-workers=<값>`을 실행한다.
3. Docker Compose와 `.env` 존재를 확인한다.
4. `.env`를 출력하지 않고 `apps`, `search`, `search-ui`, `observability` profile의 `config --quiet`를 실행한다.
5. working tree와 index의 Git 추적 파일에서 private key, AWS, GitHub, OpenAI형 token과 Slack token 패턴을 검색한다.
6. 일치 시 중복 제거한 파일 경로만 출력하고 문자열은 출력하지 않는다.
7. staged·unstaged diff 형식을 다시 확인하고 `git status --short`를 정보로 출력한다.
8. Compose 서비스 또는 volume 상태를 변경하는 명령이 없음을 정적 검사한다.

### 검증

```bash
bash -n .agents/scripts/verify-full.sh
.agents/scripts/verify-full.sh
! rg -n 'compose (up|down|start|stop|restart)|down -v|volume rm|rm -rf' .agents/scripts
```

secret 실패 경로는 임시 Git index와 임시 marker 파일을 사용하는 격리 검사로 확인한다. 실제 index, `.env`와 commit에는 marker를 추가하지 않는다.

## 8. 작업 7 — 링크·안전·전체 동작 검증

### 검증 항목

1. 설계에 정의된 12개 운영 파일이 모두 존재한다.
2. Markdown의 backtick 경로가 실제 파일 또는 이번에 생성한 파일과 일치한다.
3. `TODO`, `TBD`, `FIXME`와 도구 전용 지시가 없다.
4. 두 script가 executable이고 `bash -n`을 통과한다.
5. invalid worker와 non-Java-21 실패가 Gradle 전에 발생한다.
6. fast 검증이 현재 저장소에서 통과한다.
7. full 검증이 111개 자동 테스트와 Compose 구성 검사를 통과한다.
8. script 실행 전후 JobRadar Docker 컨테이너와 volume 목록이 동일하다.
9. `git diff --check`와 추적 파일 secret scan이 통과한다.

### 최종 명령

```bash
.agents/scripts/verify-fast.sh
.agents/scripts/verify-full.sh
git diff --check
git diff --cached --check
git status --short
```

## 9. 커밋 경계

1. 이 상세 구현 계획을 별도 documentation commit으로 남긴다.
2. 운영 문서와 script 구현을 하나의 응집된 feature commit으로 남긴다.
3. 최종 handoff에 두 commit, 테스트 수, Compose 검사와 의도적으로 제외한 live 검증을 기록한다.
