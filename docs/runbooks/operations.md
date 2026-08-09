# JobRadar 운영 Runbook

이 문서는 로컬·검증 환경의 기동 확인, 장애 분류, 안전한 재처리와 복구 절차를 정의한다. 명령은 저장소 루트에서 실행한다. 운영 환경에서는 Docker Compose 대신 사용하는 배포 시스템의 동등한 동작으로 치환하고, 비밀값은 secret manager에서 주입한다.

## 1. 기동과 기본 점검

`.env`의 identity 비밀값과 Grafana 비밀번호가 설정됐는지 확인한 후 전체 스택을 기동한다.

```bash
docker compose --profile apps --profile search --profile observability \
  up -d --build --wait
docker compose --profile apps --profile search --profile observability ps
```

Kibana가 필요하면 핵심 스택이 준비된 뒤 선택형 UI 프로필을 추가한다.

```bash
docker compose --profile search --profile search-ui up -d --wait kibana
```

정상 기준:

- `mysql`, `kafka`, `redis`, `elasticsearch`가 `healthy`
- API와 7개 워커가 `healthy`
- `grafana`가 실행 중이고 `prometheus`가 `healthy`
- 선택형 Kibana를 시작했다면 `kibana`가 `healthy`
- API readiness가 `UP`
- Flyway가 최신 migration까지 적용됨

```bash
curl --fail --silent http://localhost:8080/actuator/health/readiness | jq
curl --fail --silent http://localhost:9200/_cluster/health | jq '{status,number_of_nodes}'
curl --fail --silent http://localhost:9090/-/ready

docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE" -e \
  "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"'
```

## 2. 관리자 인증

초기 관리자 계정은 API 기동 시 `BOOTSTRAP_ADMIN_EMAIL`과 `BOOTSTRAP_ADMIN_PASSWORD`가 둘 다 있을 때만 생성된다. 기존 활성 관리자 계정을 수정하거나 승격하지 않는다.

```bash
curl --fail --silent http://localhost:8080/api/v1/auth/login \
  --request POST \
  --header 'Content-Type: application/json' \
  --data '{"email":"admin@jobradar.local","password":"관리자-비밀번호"}' \
  | jq '{tokenType,expiresAt}'
```

실제 작업에서는 응답의 `accessToken`을 임시 셸 변수로만 보관한다. 토큰과 비밀번호를 명령 기록, 티켓, 채팅, 로그에 복사하지 않는다. 최초 로그인 후 `.env`에서 bootstrap 비밀번호를 제거하고 API를 재생성한다.

```bash
docker compose --profile apps --profile search up -d --force-recreate api-server
```

## 3. 파이프라인 상태 확인

관리자 access token을 `ACCESS_TOKEN`에 둔 상태에서 최근 수집 실행을 확인한다.

```bash
curl --fail --silent http://localhost:8080/api/admin/job-sources \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq

curl --fail --silent http://localhost:8080/api/admin/crawl-runs \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" \
  | jq 'sort_by(.id) | reverse | .[:20]'
```

정상 완료된 실행은 `status=PROCESSED`, `result=FULL_SUCCESS`, `itemCount=stagingCount`이고 `processedAt`이 존재한다. `COLLECTED`가 오래 유지되면 processing consumer와 Kafka를, `REQUESTED`가 오래 유지되면 collector와 Kafka를 확인한다.

DB의 핵심 backlog를 읽기 전용으로 확인한다.

```bash
docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE" -e "
  SELECT status, COUNT(*) count FROM crawl_runs GROUP BY status;
  SELECT status, COUNT(*) count FROM outbox_events GROUP BY status;
  SELECT status, COUNT(*) count FROM dead_letter_events GROUP BY status;
  SELECT status, COUNT(*) count FROM notification_deliveries GROUP BY status;
  SELECT COUNT(*) postings FROM job_postings;
  "'
```

Outbox의 `PENDING`이 계속 증가하면 relay/Kafka를 확인한다. 소비가 정상이어도 at-least-once 전달 때문에 이벤트가 재발행될 수 있으며, `processed_events` 고유 키와 도메인 고유 키가 중복 반영을 막는다.

## 4. 관측과 경보

Prometheus target과 발화 중인 경보를 확인한다.

```bash
curl --fail --silent \
  'http://localhost:9090/api/v1/targets?state=active' \
  | jq '.data.activeTargets[] | {job:.labels.job,health,lastError}'

curl --fail --silent http://localhost:9090/api/v1/alerts \
  | jq '.data.alerts[] | {name:.labels.alertname,state,activeAt,value}'
```

Grafana의 `JobRadar Overview` dashboard는 `http://localhost:3000`에서 확인한다. 기본 경보는 앱 metrics 미노출, HTTP 5xx 비율 5% 초과, Hikari pool 85% 초과다. 애플리케이션 로그는 correlation ID로 묶는다.

```bash
docker compose logs --since=15m api-server scheduler-worker collector-worker \
  processing-worker outbox-relay notification-worker search-worker analytics-worker
```

비밀번호, JWT, refresh token, Discord webhook, SMTP 인증값이 로그에 나타나면 로그 공유를 중단하고 해당 비밀을 즉시 회전한다.

## 5. DLQ 확인과 재처리

먼저 원인과 payload가 현재 코드·스키마로 안전하게 처리되는지 확인한다. 수정 없이 같은 메시지를 반복 replay하지 않는다.

```bash
curl --fail --silent 'http://localhost:8080/api/v1/admin/dead-letters?limit=100' \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq
```

원인 수정 및 consumer 정상 상태를 확인한 뒤 단건 replay한다.

```bash
DEAD_LETTER_ID=1
curl --fail --silent \
  "http://localhost:8080/api/v1/admin/dead-letters/${DEAD_LETTER_ID}/replay" \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq
```

동일 DLQ row는 replay lease와 상태 전이로 동시 재처리를 막는다. 결과가 `REPLAYED`인지, 원래 consumer의 처리 결과와 새 DLQ 생성 여부를 함께 확인한다.

## 6. Elasticsearch 재색인

MySQL이 원본이므로 Elasticsearch 데이터 유실은 snapshot restore 없이도 복구할 수 있다. API와 search worker가 Elasticsearch에 연결된 상태에서 관리자 재색인을 실행한다.

```bash
curl --fail --silent http://localhost:8080/api/v1/admin/search/reindex \
  --request POST \
  --header "Authorization: Bearer ${ACCESS_TOKEN}" | jq

curl --fail --silent 'http://localhost:9200/_cat/aliases/jobradar-postings*?format=json' | jq
curl --fail --silent 'http://localhost:9200/_cat/indices/jobradar-postings*?format=json' | jq
```

재색인은 새 versioned index를 생성하고 read/write alias를 준비한 뒤, cursor page 단위로 MySQL을 색인한다. 진행 중 posting event는 활성 target에 dual-write된다. 프로세스가 중단되면 MySQL의 `search_reindex_state`를 사용해 다음 호출에서 같은 target을 재개한다. 완료 전 target index를 수동 삭제하지 않는다.

## 7. 장애별 복구

### Kafka

증상은 `REQUESTED`·`COLLECTED` 정체, Outbox `PENDING` 증가, consumer 로그의 broker 오류다.

```bash
docker compose restart kafka
docker compose up -d --wait kafka
docker compose restart outbox-relay collector-worker processing-worker \
  notification-worker search-worker analytics-worker
```

Outbox는 미발행 이벤트를 다시 publish하고 consumer는 event ID로 중복을 제거한다. 복구 뒤 backlog 감소와 DLQ를 확인한다.

### Redis

검색·통계 cache는 fail-open이므로 MySQL/Elasticsearch 응답은 계속 가능하지만 지연이 증가할 수 있다. 공식 API rate limiter는 fail-closed하므로 collector가 외부 요청을 중단하고 재시도 가능한 실패로 기록한다.

```bash
docker compose restart redis
docker compose up -d --wait redis
```

Redis cache는 원본이 아니므로 별도 데이터 복원 없이 warm-up한다. 재기동 뒤 collector의 `SOURCE_RATE_LIMITED` 또는 Redis 연결 오류가 멈췄는지 확인한다.

### MySQL

MySQL 장애 중에는 원본 변경, 인증, 수집, Outbox 처리를 중단한다. 쓰기 트래픽을 차단하고 볼륨을 삭제하지 않은 채 재기동한다.

```bash
docker compose restart mysql
docker compose up -d --wait mysql
```

health와 Flyway 이력을 확인한 뒤 애플리케이션을 재기동하고 Outbox/crawl backlog를 관찰한다. 데이터 손상 또는 볼륨 유실이면 검증된 backup을 새 빈 database에 복원한다.

### Elasticsearch

검색 API는 일시적으로 검색 불가 응답을 낼 수 있지만 수집과 MySQL 저장은 계속된다.

```bash
docker compose --profile search restart elasticsearch
docker compose --profile search up -d --wait elasticsearch
docker compose --profile search restart search-worker
```

cluster가 복구되지 않거나 index가 손실되면 6절의 관리자 재색인을 실행한다. 별도 검색 색인을 MySQL 원본보다 우선해 복원하지 않는다.

exit code 137 또는 `OOMKilled=true`라면 먼저 선택형 Kibana와 이 Compose 프로젝트 밖의 불필요한 개발 컨테이너를 중지한다. Elasticsearch heap을 cgroup 상한과 같은 값으로 올리지 않는다. 기본 개발 설정은 512MiB heap과 1.5GiB 컨테이너 상한으로 native·mmap 영역을 남긴다.

```bash
docker inspect jobradar-elasticsearch-1 \
  --format 'oom={{.State.OOMKilled}} exit={{.State.ExitCode}}'
docker stats --no-stream
```

### 알림 공급자

SMTP/Discord가 명확한 실패를 반환하면 지수 backoff 대상이 되고 retry poller가 lease를 잡아 재시도한다. 전송 성공 여부가 불명확하면 `UNKNOWN`으로 남겨 자동 재발송하지 않는다. 운영자가 공급자 로그와 수신 결과를 확인한 후 수동 정책을 결정한다.

## 8. MySQL backup과 restore

백업은 데이터 변경량이 적은 시간대에 만들고 암호화된 저장소에 보관한다.

```bash
mkdir -p backups
docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump \
  --single-transaction --routines --triggers \
  -u"$MYSQL_USER" "$MYSQL_DATABASE"' \
  > backups/jobradar.sql
```

복원은 기존 데이터를 덮어쓸 수 있는 파괴적 작업이다. 대상 database 이름과 backup 무결성을 확인하고 API·워커를 중지한 유지보수 창에서만 수행한다.

```bash
docker compose stop api-server scheduler-worker collector-worker processing-worker \
  outbox-relay notification-worker search-worker analytics-worker

docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE"' \
  < backups/jobradar.sql
```

복원 후 Flyway history, 주요 row 수와 foreign key 오류를 확인하고 애플리케이션을 기동한다. Elasticsearch는 MySQL에서 재색인한다. backup 파일에는 사용자·알림·암호화된 webhook 등 민감 데이터가 있으므로 Git에 추가하지 않는다.

## 9. 비밀 회전과 종료

- SMTP·Grafana 비밀번호는 공급자에서 회전한 뒤 배포 환경을 갱신하고 해당 서비스만 재생성한다.
- `IDENTITY_JWT_SECRET` 회전은 기존 access token을 모두 무효화한다.
- `IDENTITY_ENCRYPTION_KEY`는 DB에 저장된 Discord webhook 복호화에 필요하다. 단순 교체하면 기존 채널을 읽을 수 없으므로 구 키로 복호화하고 신 키로 재암호화하는 별도 migration 없이 회전하지 않는다.

Spring Boot 앱은 graceful shutdown을 사용한다. 데이터 보존 종료:

```bash
docker compose --profile apps --profile search --profile search-ui --profile observability down
```

운영 데이터가 있는 환경에서는 `down -v`, volume prune, Elasticsearch index 수동 삭제, MySQL database drop을 복구 계획 없이 실행하지 않는다.
