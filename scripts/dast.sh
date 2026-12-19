#!/usr/bin/env bash
# DAST: OWASP ZAP attacks the API running in the kind cluster, using its OpenAPI description.
# Exits with an error on any alert, warnings included. Report: reports/zap.html
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p reports && chmod 777 reports # ZAP runs as another user inside its container
export MSYS_NO_PATHCONV=1
docker run --rm --network kind -v "$(pwd -W 2>/dev/null || pwd)/reports:/zap/wrk" zaproxy/zap-stable \
  zap-api-scan.py -f openapi -t http://devops-control-plane:30080/v3/api-docs \
  -r zap.html -w zap.md | tee reports/zap.txt
