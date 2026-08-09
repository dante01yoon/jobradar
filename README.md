# JobRadar

JobRadar는 관심 기업의 공식 채용 페이지를 수집해 신규·변경·종료 공고를 탐지하고 알리는 백엔드 학습 프로젝트다.

현재 구현 주기는 `JobSource → CrawlRun → staging → JobPosting → Outbox` 최소 수직 흐름이다. 상세 설계와 작업 순서는 다음 문서에 있다.

- [전체 설계](2026-08-08-jobradar-design.md)
- [기반 설계](docs/superpowers/specs/2026-08-09-jobradar-foundation-design.md)
- [구현 계획](docs/superpowers/plans/2026-08-09-jobradar-foundation-implementation.md)

## 요구 사항

- JDK 21
- Docker와 Docker Compose

시스템 Gradle은 필요하지 않으며 저장소의 Gradle Wrapper를 사용한다.

## 로컬 인프라

```bash
cp .env.example .env
docker compose up -d --wait mysql kafka
docker compose ps
```

종료하려면 다음 명령을 사용한다.

```bash
docker compose down
```

## 빌드와 테스트

```bash
./gradlew clean test
```

애플리케이션 실행과 E2E 검증 명령은 수직 파이프라인 구현과 함께 추가한다.
