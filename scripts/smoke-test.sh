#!/usr/bin/env bash
# Creates, reads and deletes a task through the deployed API.
# Usage: scripts/smoke-test.sh [base-url]   (default: the kind cluster)
set -euo pipefail
url="${1:-http://localhost:8081}"
created=$(curl -fsS -X POST "$url/api/tasks" -H 'Content-Type: application/json' -d '{"title":"smoke test"}')
id=$(sed -E 's/.*"id":"([^"]+)".*/\1/' <<<"$created")
task=$(curl -fsS "$url/api/tasks/$id")
grep -q '"title":"smoke test"' <<<"$task"
curl -fsS -X DELETE "$url/api/tasks/$id"
test "$(curl -s -o /dev/null -w '%{http_code}' "$url/api/tasks/$id")" = 404
# Read the whole page first: "curl | grep -q" fails because grep stops reading at the first match
metrics=$(curl -fsS "$url/actuator/prometheus")
grep -q '^http_server_requests_seconds_count' <<<"$metrics"
echo "Smoke test passed on $url"
