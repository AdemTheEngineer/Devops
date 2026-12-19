#!/usr/bin/env bash
# Creates, reads and deletes a task through the deployed API.
# Usage: scripts/smoke-test.sh [base-url]   (default: the kind cluster)
set -euo pipefail
url="${1:-http://localhost:8081}"
created=$(curl -fsS -X POST "$url/api/tasks" -H 'Content-Type: application/json' -d '{"title":"smoke test"}')
id=$(sed -E 's/.*"id":"([^"]+)".*/\1/' <<<"$created")
curl -fsS "$url/api/tasks/$id" | grep -q '"title":"smoke test"'
curl -fsS -X DELETE "$url/api/tasks/$id"
test "$(curl -s -o /dev/null -w '%{http_code}' "$url/api/tasks/$id")" = 404
curl -fsS "$url/actuator/prometheus" | grep -q '^http_server_requests_seconds_count'
echo "Smoke test passed on $url"
