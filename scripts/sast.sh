#!/usr/bin/env bash
# SAST: static scan of the code, Dockerfile, manifests and workflow with Semgrep.
# Exits with an error when there is at least one finding. Report: reports/semgrep.txt
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p reports
export MSYS_NO_PATHCONV=1 # Git Bash on Windows: do not rewrite container paths
docker run --rm -v "$(pwd -W 2>/dev/null || pwd):/src" -w /src semgrep/semgrep:1.190.0 \
  semgrep scan --metrics=off --error --exclude reports --exclude target --exclude tools \
  --config p/java --config p/dockerfile --config p/kubernetes --config p/github-actions --config p/secrets \
  . 2>&1 | tee reports/semgrep.txt
