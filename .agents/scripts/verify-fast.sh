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

log_step "staged·unstaged diff 형식 확인"
git diff --check
git diff --cached --check

log_step "증분 전체 테스트"
./gradlew test --no-daemon --max-workers="$VERIFY_WORKERS"

printf '\n[PASS] 빠른 검증이 완료됐습니다.\n'
