<img src="frontend/public/logo.svg" alt="JobRadar" width="220">

JobRadar is a Java 21 backend that periodically collects official job postings from the companies you care about, detects new, changed, closed, and reopened listings, and exposes them through search, analytics, and notifications. A single repository holds clearly separated domain modules, run as an API server plus independent worker processes. MySQL is the system of record and a Kafka Transactional Outbox drives everything downstream.

- [Product design](2026-08-08-jobradar-design.md) (Korean)
- [Foundation design](docs/superpowers/specs/2026-08-09-jobradar-foundation-design.md) (Korean)
- [Implementation plan](docs/superpowers/plans/2026-08-09-jobradar-foundation-implementation.md) (Korean)
- [Frontend](frontend/README.md)
- [Operations runbook](docs/runbooks/operations.md) (Korean)
- [Performance report](docs/performance/2026-08-09-performance-report.md) (Korean)
- [Release verification](docs/verification/2026-08-09-release-verification.md) (Korean)

## Scope

```mermaid
flowchart LR
    API[API Server] --> MySQL[(MySQL)]
    Scheduler[Scheduler] --> MySQL
    Scheduler --> Outbox[(Transactional Outbox)]
    OutboxRelay[Outbox Relay] --> Kafka[(Kafka)]
    Kafka --> Collector[Collector]
    Collector --> Staging[(MySQL staging)]
    Collector --> Outbox
    Kafka --> Processor[Processor]
    Processor --> MySQL
    Processor --> Outbox
    Kafka --> SearchWorker[Search Worker]
    SearchWorker --> ES[(Elasticsearch + Nori)]
    Kafka --> Notification[Notification Worker]
    Notification --> MySQL
    Kafka --> Analytics[Analytics Worker]
    Analytics --> MySQL
    API --> Redis[(Redis cache)]
    Collector --> Redis
```

The following works today.

- Admin registration of companies and sources, MySQL lease-based dynamic scheduling, manual crawl requests
- Official Ashby and Greenhouse API collection, plus Saramin RSS and Wanted/JobKorea HTML fixture adapters
- Kafka events that reference MySQL staging rows, generation-inversion protection, canonical postings with source history and versioning
- BCrypt, JWT access tokens, rotating refresh token families with reuse detection, email verification state, `USER`/`ADMIN` roles
- Watch conditions by company, region, career range, job role, and skill; exactly-once internal inbox; immediate, hourly, and daily delivery plans
- Email and Discord delivery, retry leases, `UNKNOWN` preserved when the outcome cannot be confirmed
- Elasticsearch 9 + Nori search, Redis cache-aside, version-ordered indexing, resumable alias reindexing
- Skill, career, company, and region analytics; Kafka DLQ persistence with operator replay
- Prometheus alerts and Grafana dashboards

## Requirements

- JDK 21
- Docker and Docker Compose
- `jq`, for the JSON handling in the example commands

A system Gradle installation is not required — use the repository's Gradle Wrapper.

## Running the full stack locally

Create the environment file and fill in the secrets.

```bash
cp .env.example .env
openssl rand -base64 32
openssl rand -base64 32
```

Put the two outputs into `IDENTITY_JWT_SECRET` and `IDENTITY_ENCRYPTION_KEY` in `.env`. To create a local admin once, also set:

```dotenv
BOOTSTRAP_ADMIN_EMAIL=admin@jobradar.local
BOOTSTRAP_ADMIN_PASSWORD=a-unique-password-of-at-least-12-characters
```

The password must be at least 12 characters — there is no complexity requirement, but a shorter value makes the API server fail to start. Bootstrap never overwrites an existing active admin, so use a fresh email if you need another account. Once the account is created and login is confirmed, clear the bootstrap password from `.env` and recreate the API container; leaving a plaintext password in the environment is unnecessary risk. `.env` is not tracked by Git.

Start the application, search, and observability stacks.

```bash
docker compose --profile apps --profile search --profile observability \
  up -d --build --wait
docker compose --profile apps --profile search --profile observability ps
```

Kibana is not required for search to work and uses a lot of memory, so it lives in its own profile. With 8 GiB or less of Docker Desktop memory, start it only after the core stack above is healthy.

```bash
docker compose --profile search --profile search-ui up -d --wait kibana
```

| Service | Address |
|---|---|
| API / health | `http://localhost:8080` / `/actuator/health` |
| Elasticsearch | `http://localhost:9200` |
| Kibana (optional) | `http://localhost:5601` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |

The local Grafana account comes from `GRAFANA_ADMIN_USER` and `GRAFANA_ADMIN_PASSWORD` in `.env`. Always change these outside local development.

To run only MySQL, Kafka, and Redis, name the services explicitly.

```bash
docker compose up -d --wait mysql kafka redis
```

A clean shutdown preserves data.

```bash
docker compose --profile apps --profile search --profile search-ui --profile observability down
```

`docker compose down -v` irrecoverably deletes MySQL, Elasticsearch, Redis, Prometheus, and Grafana data. Use it only when a reset is clearly what you want.

## Admin login and a collection end-to-end run

Log in as the bootstrap admin to get an access token.

```bash
ACCESS_TOKEN=$(curl --silent http://localhost:8080/api/v1/auth/login \
  --header 'Content-Type: application/json' \
  --data '{"email":"admin@jobradar.local","password":"a-unique-password-of-at-least-12-characters"}' \
  | jq -r '.accessToken')
```

Register a fixture company and an HTML source, then drive the whole asynchronous pipeline.

```bash
COMPANY_ID=$(curl --silent http://localhost:8080/api/admin/companies \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" \
  --header 'Content-Type: application/json' \
  --data '{"name":"Wanted Fixture"}' | jq -r '.id')

SOURCE_ID=$(curl --silent http://localhost:8080/api/admin/job-sources \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" \
  --header 'Content-Type: application/json' \
  --data "{\"companyId\":${COMPANY_ID},\"sourceType\":\"HTML\",\"externalCompanyKey\":\"wanted-fixture\",\"configuration\":{\"fixture\":\"fixtures/wanted-jobs.html\"},\"crawlIntervalSeconds\":3600}" \
  | jq -r '.id')

curl --silent "http://localhost:8080/api/admin/job-sources/${SOURCE_ID}/crawl" \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq

curl --silent http://localhost:8080/api/admin/crawl-runs \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq
curl --silent 'http://localhost:8080/api/postings?afterId=0&size=100' | jq
curl --silent 'http://localhost:8080/api/v1/job-postings?query=backend' | jq
```

The scheduler may run first right after a source is created, so a manual run can land on generation 2 or higher. Generations increase monotonically per source, and a late-finishing older generation never overwrites newer state.

### Source configuration examples

Register these through the same admin API, changing only `configuration`.

| Purpose | `sourceType` | `configuration` |
|---|---|---|
| OpenAI official board | `API` | `{"provider":"ASHBY","board":"openai","rateLimitCapacity":5,"rateLimitRefillSeconds":60}` |
| Linear official board | `API` | `{"provider":"ASHBY","board":"linear"}` |
| Cloudflare official board | `API` | `{"provider":"GREENHOUSE","board":"cloudflare"}` |
| Saramin mock RSS | `RSS` | `{"fixture":"fixtures/saramin-jobs.xml"}` |
| Wanted mock HTML | `HTML` | `{"fixture":"fixtures/wanted-jobs.html"}` |
| JobKorea mock HTML | `HTML` | `{"fixture":"fixtures/jobkorea-jobs.html"}` |
| Deterministic JSON test | `FIXTURE` | `{"fixture":"fixtures/openai-jobs.json"}` |

The API adapter pins HTTPS endpoints and applies response size limits, timeouts, redirect blocking, and a Redis-backed per-source rate limit. RSS and HTML are deliberately classpath-fixture only — they reproduce external job platforms for testing — and block path traversal, XML external entities, and DTDs. `BROWSER` is intentionally unimplemented: none of the three current collection targets requires JavaScript rendering.

## API overview

Every response carries `X-Correlation-Id`. Errors use the shared `ApiError` shape.

| Access | Method | Path | Role |
|---|---|---|---|
| Public | `POST` | `/api/v1/auth/signup`, `/login`, `/refresh`, `/logout` | Account and token lifecycle |
| Public | `POST` | `/api/v1/auth/email-verifications`, `/resend` | Email verification |
| Public | `GET` | `/api/postings`, `/api/postings/{id}` | Cursor-based reads of the system of record |
| Public | `GET` | `/api/v1/job-postings`, `/{id}` | Elasticsearch search and detail |
| Public | `GET` | `/api/v1/analytics/**` | Skill, career, company, and region analytics |
| User | `GET` | `/api/v1/companies` | Company list for watch registration |
| User | `POST/GET/PATCH/PUT/DELETE` | `/api/v1/watch-subscriptions/**` | Watch condition management |
| User | `GET/PATCH` | `/api/v1/alerts/**` | Inbox reads and read-marking |
| User | `PUT` | `/api/v1/notification-schedule` | `IMMEDIATE` / `HOURLY` / `DAILY` |
| User | `POST` | `/api/v1/notification-channels/email`, `/discord` | External channel registration |
| Admin | `POST/GET` | `/api/admin/companies`, `/job-sources`, `/crawl-runs` | Company, source, and collection operations |
| Admin | `GET/POST` | `/api/v1/admin/dead-letters/**` | DLQ inspection and replay |
| Admin | `POST` | `/api/v1/admin/search/reindex` | Zero-downtime alias reindex |

User and admin APIs require `Authorization: Bearer <accessToken>`. Refresh and logout use a `Secure`, `HttpOnly`, `SameSite=Strict` refresh cookie with a double Origin/CSRF check, so a browser integration must be served over HTTPS — or go through a server-side proxy, which is what the bundled frontend does.

## Frontend

`frontend/` is the Next.js web client. It serves the public pages (job search, posting detail, hiring analytics) and a `ROLE_ADMIN` console at `/admin` (company and source registration, manual crawls, crawl history, DLQ replay, search reindex). The browser never calls the Spring API directly — the Next server makes every request — and admin tokens travel only in a sealed `httpOnly` cookie.

Every screen is available in Korean and English. There is no locale segment in the URL: the language comes from the `NEXT_LOCALE` cookie set by the header toggle, falling back to `Accept-Language` and then Korean.

```bash
cd frontend
cp .env.example .env.local
openssl rand -base64 32   # put this in JOBRADAR_SESSION_SECRET in .env.local
npm install
npm run dev
```

It serves `http://localhost:3000`, with the admin console at `/admin`. Log in with the bootstrap admin account above.

> Grafana also publishes on port 3000. When the `observability` profile is running, start the frontend elsewhere (`npm run dev -- --port 3001`). The admin console is unaffected by the port because it never issues cross-origin browser requests; if you later add a page that calls the API directly from the browser, match `IDENTITY_ALLOWED_ORIGINS` in `.env` to the port you chose.

Environment variables and behavioural rules are documented in the [frontend README](frontend/README.md).

## Build and test

The full automated suite:

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
  ./gradlew clean test --no-daemon --max-workers=1
```

The default suite covers pure domain rules, Spring Modulith boundaries, MySQL Testcontainers, Kafka duplication and DLQ handling, and API security contracts. The live tests below really use the corresponding local service or the public internet, so run them explicitly.

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_SOURCE_TESTS=true \
  ./gradlew :adapters:source-api:test \
  --tests '*collectsThreeCurrentOfficialCompanyBoards' --rerun-tasks

JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_ELASTICSEARCH_TESTS=true \
  ./gradlew :modules:search:test --tests '*ElasticsearchLiveIntegrationTest' --rerun-tasks

JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home \
LIVE_REDIS_TESTS=true \
  ./gradlew :platform:redis:test --tests '*LiveIntegrationTest' --rerun-tasks
```

The one-million-posting measurements and the script to reproduce them are in the [performance report](docs/performance/2026-08-09-performance-report.md). Locally measured p95: Elasticsearch cache miss 48.082 ms, cache hit 3.451 ms, MySQL cursor list 7.842 ms, single fetch 7.563 ms. These are development-machine numbers and are not presented as production SLOs.

## Failure and security principles

- MySQL is the canonical source of truth. Kafka messages carry a `crawlRunId` reference rather than a large collected body.
- The outbox and consumer idempotency absorb at-least-once delivery; malformed Kafka events are preserved in the MySQL DLQ and the `.DLT` topic.
- The read cache fails open to the system of record when Redis is down, but external API rate limiting fails closed to prevent over-calling.
- Search indexing ignores events with a lower `postingVersion`; reindexing dual-writes to a new index and swaps the alias.
- External notifications stay `UNKNOWN` when success cannot be confirmed, and are never automatically re-sent.
- JWT and encryption keys, SMTP credentials, Discord webhooks, passwords, and personal data never go into Git or error responses.

For outage triage, DLQ replay, search reindexing, and backup and restore procedures, follow the [operations runbook](docs/runbooks/operations.md).
