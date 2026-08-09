#!/usr/bin/env bash

set -Eeuo pipefail

CURRENT_STEP="초기화"

on_error() {
  local exit_code=$?
  printf '[FAIL] %s (exit %s)\n' "$CURRENT_STEP" "$exit_code" >&2
  exit "$exit_code"
}

trap on_error ERR

log_step() {
  CURRENT_STEP=$1
  printf '\n==> %s\n' "$CURRENT_STEP"
}

fail() {
  printf '[FAIL] %s\n' "$1" >&2
  exit 1
}

require_command() {
  command -v "$1" >/dev/null 2>&1 || fail "필수 명령을 찾을 수 없습니다: $1"
}

java_major() {
  local java_bin=$1
  "$java_bin" -XshowSettings:properties -version 2>&1 \
    | awk -F= '/^[[:space:]]*java\.specification\.version[[:space:]]*=/ {gsub(/[[:space:]]/, "", $2); print $2; exit}'
}

select_java_21() {
  local candidate=""
  local detected="찾을 수 없음"
  local major=""

  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    candidate="${JAVA_HOME}/bin/java"
    major="$(java_major "$candidate" || true)"
    detected="${major:-알 수 없음} (JAVA_HOME)"
    if [[ "$major" == "21" ]]; then
      JAVA_BIN=$candidate
      export JAVA_HOME
      return
    fi
  fi

  if [[ "$(uname -s)" == "Darwin" && -x /usr/libexec/java_home ]]; then
    local mac_java_home=""
    mac_java_home="$(/usr/libexec/java_home -v 21 2>/dev/null || true)"
    if [[ -n "$mac_java_home" && -x "$mac_java_home/bin/java" ]]; then
      candidate="$mac_java_home/bin/java"
      major="$(java_major "$candidate" || true)"
      if [[ "$major" == "21" ]]; then
        JAVA_HOME=$mac_java_home
        JAVA_BIN=$candidate
        export JAVA_HOME
        PATH="$JAVA_HOME/bin:$PATH"
        export PATH
        return
      fi
    fi
  fi

  if command -v java >/dev/null 2>&1; then
    candidate="$(command -v java)"
    major="$(java_major "$candidate" || true)"
    detected="${major:-알 수 없음} (PATH)"
    if [[ "$major" == "21" ]]; then
      unset JAVA_HOME || true
      JAVA_BIN=$candidate
      return
    fi
  fi

  fail "Java 21이 필요합니다. 감지 결과: $detected"
}

scan_git_view() {
  local view=$1
  local output=""
  local status=0

  if [[ "$view" == "index" ]]; then
    if output="$(git grep --cached -I -l -E -e "$SECRET_PATTERN" \
        -- . ':(exclude).agents/scripts/verify-full.sh')"; then
      SCAN_OUTPUT=$output
      return
    else
      status=$?
    fi
  else
    if output="$(git grep -I -l -E -e "$SECRET_PATTERN" \
        -- . ':(exclude).agents/scripts/verify-full.sh')"; then
      SCAN_OUTPUT=$output
      return
    else
      status=$?
    fi
  fi

  if [[ "$status" -ne 1 ]]; then
    fail "Git 추적 파일 secret 검사 중 오류가 발생했습니다: $view"
  fi

  SCAN_OUTPUT=""
}

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd -P)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/../.." >/dev/null 2>&1 && pwd -P)"
cd "$REPO_ROOT"

log_step "입력과 저장소 확인"
require_command git
[[ -d .git ]] || fail "Git 저장소 루트에서 실행할 수 없습니다: $REPO_ROOT"
[[ -x ./gradlew ]] || fail "실행 가능한 Gradle Wrapper가 없습니다: $REPO_ROOT/gradlew"

VERIFY_WORKERS="${VERIFY_MAX_WORKERS:-1}"
[[ "$VERIFY_WORKERS" =~ ^[1-9][0-9]*$ ]] \
  || fail "VERIFY_MAX_WORKERS는 양의 정수여야 합니다."

log_step "Java 21 확인"
select_java_21
printf '사용 Java: '
"$JAVA_BIN" -version 2>&1 | head -n 1

log_step "검증 전 diff 형식 확인"
git diff --check
git diff --cached --check

log_step "clean 전체 테스트"
./gradlew clean test --no-daemon --max-workers="$VERIFY_WORKERS"

log_step "Docker Compose 구성 확인"
require_command docker
docker compose version >/dev/null
[[ -f .env ]] || fail ".env가 필요합니다. .env.example을 복사하고 identity 비밀값을 설정하세요."
docker compose \
  --profile apps \
  --profile search \
  --profile search-ui \
  --profile observability \
  config --quiet

log_step "Git 추적 파일 secret pattern 확인"
SECRET_PATTERN='-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----|AKIA[0-9A-Z]{16}|gh[pousr]_[A-Za-z0-9_]{20,}|sk-[A-Za-z0-9_-]{20,}|xox[baprs]-[A-Za-z0-9-]{10,}|AIza[0-9A-Za-z_-]{30,}'
SCAN_OUTPUT=""
scan_git_view working
working_paths=$SCAN_OUTPUT
scan_git_view index
index_paths=$SCAN_OUTPUT
secret_paths="$(printf '%s\n%s\n' "$working_paths" "$index_paths" | sed '/^$/d' | sort -u)"
if [[ -n "$secret_paths" ]]; then
  printf '[FAIL] 비밀값으로 의심되는 내용이 Git 추적 파일에 있습니다. 값은 출력하지 않습니다.\n' >&2
  printf '%s\n' "$secret_paths" >&2
  exit 1
fi

log_step "최종 diff 형식 확인"
git diff --check
git diff --cached --check

log_step "작업 트리 정보"
git status --short

printf '\n[PASS] 전체 검증이 완료됐습니다.\n'
