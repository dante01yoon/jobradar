#!/usr/bin/env python3
"""Seed a disposable local JobRadar Elasticsearch index through the bulk API."""

from __future__ import annotations

import argparse
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request


def request(endpoint: str, method: str, path: str, body: bytes | None = None) -> bytes:
    headers = {"Accept": "application/json"}
    if body is not None:
        headers["Content-Type"] = "application/x-ndjson" if path == "/_bulk" else "application/json"
    call = urllib.request.Request(endpoint + path, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(call, timeout=120) as response:
            return response.read()
    except urllib.error.HTTPError as error:
        details = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"Elasticsearch {method} {path} failed: HTTP {error.code}: {details}") from error


def document(posting_id: int) -> dict[str, object]:
    company_id = posting_id % 1_000 + 1
    career_min = posting_id % 8
    locations = ("Seoul", "New York", "Remote", "San Francisco", "Atlanta")
    return {
        "id": posting_id,
        "companyId": company_id,
        "title": f"Backend Engineer {posting_id}",
        "description": f"Java Spring Kafka MySQL Redis 분산 시스템 플랫폼 개발 {posting_id}",
        "location": locations[posting_id % len(locations)],
        "career": f"{career_min}-{career_min + 3} years",
        "employmentType": "FULL_TIME",
        "publishedAt": "2026-08-09T00:00:00Z",
        "expiresAt": None,
        "status": "OPEN" if posting_id % 10 else "CLOSED",
        "postingVersion": 1,
    }


def bulk_body(start: int, end: int) -> bytes:
    lines: list[str] = []
    for posting_id in range(start, end):
        lines.append(json.dumps(
            {"index": {"_index": "jobradar-postings-write", "_id": posting_id}},
            separators=(",", ":"),
        ))
        lines.append(json.dumps(document(posting_id), separators=(",", ":"), ensure_ascii=False))
    return ("\n".join(lines) + "\n").encode("utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--endpoint", default="http://127.0.0.1:9201")
    parser.add_argument("--count", type=int, default=1_000_000)
    parser.add_argument("--batch-size", type=int, default=5_000)
    args = parser.parse_args()

    parsed = urllib.parse.urlparse(args.endpoint)
    if parsed.scheme != "http" or parsed.hostname not in {"127.0.0.1", "localhost"}:
        parser.error("endpoint must be a local HTTP Elasticsearch instance")
    if not 1 <= args.count <= 2_000_000:
        parser.error("count must be between 1 and 2,000,000")
    if not 100 <= args.batch_size <= 10_000:
        parser.error("batch-size must be between 100 and 10,000")

    request(
        args.endpoint,
        "PUT",
        "/jobradar-postings-write/_settings",
        json.dumps({"index": {"refresh_interval": "-1", "number_of_replicas": 0}}).encode(),
    )
    started = time.monotonic()
    indexed = 0
    for start in range(1, args.count + 1, args.batch_size):
        end = min(start + args.batch_size, args.count + 1)
        response = json.loads(request(args.endpoint, "POST", "/_bulk", bulk_body(start, end)))
        if response.get("errors"):
            first_error = next(
                item for item in response.get("items", []) if item.get("index", {}).get("error")
            )
            raise RuntimeError(f"bulk indexing failed: {first_error}")
        indexed += end - start
        if indexed % 100_000 == 0 or indexed == args.count:
            elapsed = time.monotonic() - started
            print(f"indexed={indexed} elapsed_seconds={elapsed:.1f}", flush=True)

    request(
        args.endpoint,
        "PUT",
        "/jobradar-postings-write/_settings",
        json.dumps({"index": {"refresh_interval": "1s"}}).encode(),
    )
    request(args.endpoint, "POST", "/jobradar-postings-write/_refresh")
    count = json.loads(request(args.endpoint, "GET", "/jobradar-postings-read/_count"))["count"]
    elapsed = time.monotonic() - started
    print(json.dumps({"indexed": indexed, "visible": count, "elapsed_seconds": round(elapsed, 1)}))
    return 0 if count == args.count else 1


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, RuntimeError, ValueError) as error:
        print(str(error), file=sys.stderr)
        raise SystemExit(1)
