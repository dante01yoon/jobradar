#!/bin/sh
set -eu

URL_TEMPLATE=${1:?Usage: http-p95.sh URL [requests] [concurrency]}
REQUESTS=${2:-200}
CONCURRENCY=${3:-10}

case "$REQUESTS:$CONCURRENCY" in
  *[!0-9:]* | 0:* | *:0)
    echo "requests and concurrency must be positive integers" >&2
    exit 2
    ;;
esac

RESULTS_FILE=$(mktemp -t jobradar-http-times.XXXXXX)
cleanup() {
  rm -f "$RESULTS_FILE"
}
trap cleanup EXIT INT TERM

export URL_TEMPLATE RESULTS_FILE
seq 1 "$REQUESTS" | xargs -P "$CONCURRENCY" -n 1 sh -c '
  request_number=$1
  url=$(printf "%s" "$URL_TEMPLATE" | sed "s/{{i}}/$request_number/g")
  curl --fail --silent --show-error --output /dev/null \
    --write-out "%{time_total}\n" "$url" >> "$RESULTS_FILE"
' _

observed=$(wc -l < "$RESULTS_FILE" | tr -d ' ')
if [ "$observed" -ne "$REQUESTS" ]; then
  echo "expected $REQUESTS samples but captured $observed" >&2
  exit 1
fi

sort -n "$RESULTS_FILE" | awk -v count="$REQUESTS" -v concurrency="$CONCURRENCY" '
  { samples[NR] = $1; sum += $1 }
  END {
    p50 = int((count * 50 + 99) / 100)
    p95 = int((count * 95 + 99) / 100)
    p99 = int((count * 99 + 99) / 100)
    printf "{\"requests\":%d,\"concurrency\":%d,\"mean_ms\":%.3f,\"p50_ms\":%.3f,\"p95_ms\":%.3f,\"p99_ms\":%.3f,\"max_ms\":%.3f}\n", count, concurrency, (sum / count) * 1000, samples[p50] * 1000, samples[p95] * 1000, samples[p99] * 1000, samples[count] * 1000
  }
'
