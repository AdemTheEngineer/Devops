# Task API: final report

**Goal.** Build a small REST API and take it through the whole DevOps cycle: code, tests, containers, CI/CD, monitoring, security and Kubernetes.

## Architecture and tools

Task API creates, reads, updates and deletes tasks (Java 25, Spring Boot 4, 146 lines). Tasks are stored in Redis, not in the API's memory, so several copies of the API can run at once and share the same data.

| Area | Tools | What they do |
|---|---|---|
| Containers | Docker, Compose | Two-stage image, non-root user; one command starts the full stack |
| CI/CD | GitHub Actions, GHCR | Tests and static scan, then image build, deployment to a temporary cluster, live scan, publication |
| Observability | Prometheus, Grafana, Jaeger | Metrics, dashboard, alerts, traces |
| Security | Semgrep, OWASP ZAP | Static (SAST) and dynamic (DAST) scans |
| Deployment | Kubernetes (kind) | Two API pods, one Redis with a persistent volume |

The pipeline publishes an image only from `main` and only if every check passes. It proves that a version can be deployed, but does not update a permanent server.

## Observability

- **Metrics:** request count, response time and tasks added. An alert fires when more than 5% of requests fail for 10 minutes.
- **Logs:** one JSON line per request, with method, path, status, duration and trace id.
- **Traces:** one trace per request, including its Redis commands. The trace id links a log line to its trace.

## Security

| Scan | Found | Fix | Now |
|---|---|---|---|
| SAST (126 rules) | 7 findings | GitHub Actions pinned to exact commits | 0 |
| DAST (120 checks) | 1 warning | Missing security header added | 0 |

Pods run without root rights and with a read-only file system. Main limit: the API has no authentication.

## Kubernetes

Updates are rolling, so two pods stay ready at all times. Liveness probes restart a blocked pod; readiness probes stop traffic to a pod that cannot reach Redis. In local tests, a deleted API pod was replaced automatically, and tasks survived the deletion of the Redis pod.

## Lessons learned

- **Measure "zero downtime".** The first rolling update lost 12 of 1,578 requests. After adding a 5-second pause before shutdown, two more updates lost 0 of 4,696.
- **Test with real services.** Integration tests showed that a task sent without `done` was wrongly refused.
- **Scan the pipeline too.** All seven SAST findings were in the workflow file, not in the Java code.

**Next steps:** authentication, monitoring inside Kubernetes, and a cloud deployment.
