# Task API

A small REST API for managing tasks, built with Spring Boot 4 and Java 25. The API is simple on
purpose (146 lines): the project is about everything around it, from tests and containers to
CI/CD, observability, security scans and Kubernetes.

```mermaid
flowchart LR
  client([Client]) --> api[Task API<br/>Spring Boot]
  api --> redis[(Redis)]
  prometheus[Prometheus] -- scrapes metrics --> api
  grafana[Grafana] --> prometheus
  api -- sends traces --> jaeger[Jaeger]
```

## Requirements

| To do this | You need |
| --- | --- |
| Run everything with Docker | Docker with Compose |
| Build and test the code | JDK 25 and Docker (the tests start a real Redis) |
| Deploy to Kubernetes | [kind](https://kind.sigs.k8s.io) and kubectl |

On Windows, run the commands in Git Bash.

## Run with Docker Compose

```bash
docker compose up -d --build
```

| Service | URL |
| --- | --- |
| API | <http://localhost:8080/api/tasks> |
| API documentation (Swagger UI) | <http://localhost:8080/swagger-ui/index.html> |
| Grafana dashboard | <http://localhost:3000> |
| Prometheus | <http://localhost:9090> |
| Jaeger (traces) | <http://localhost:16686> |

Stop with `docker compose down`. Add `-v` to delete the stored tasks too.

## Run without the API container

```bash
docker run -d --name redis -p 127.0.0.1:6379:6379 redis:8.6-alpine
./mvnw spring-boot:run
```

Run the tests with `./mvnw verify`. `JAVA_HOME` must point to a JDK 25.

| Variable | Default | Purpose |
| --- | --- | --- |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | not set | Where traces are sent. Nothing is sent when it is not set |

## API examples

| Method | Path | Success | Errors |
| --- | --- | --- | --- |
| GET | `/api/tasks` | 200 | |
| GET | `/api/tasks/{id}` | 200 | 404 |
| POST | `/api/tasks` | 201 | 400 |
| PUT | `/api/tasks/{id}` | 200 | 400, 404 |
| DELETE | `/api/tasks/{id}` | 204 | 404 |

`title` is required (200 characters at most). `done` is optional and false by default.

```bash
# Create
curl -X POST http://localhost:8080/api/tasks \
  -H "Content-Type: application/json" -d '{"title":"Write the report"}'
# {"id":"3e5852f1-1226-4c42-ac4c-7885b5a27ac6","title":"Write the report","done":false}

# List, then read one
curl http://localhost:8080/api/tasks
curl http://localhost:8080/api/tasks/<id>

# Mark as done
curl -X PUT http://localhost:8080/api/tasks/<id> \
  -H "Content-Type: application/json" -d '{"title":"Write the report","done":true}'

# Delete
curl -X DELETE http://localhost:8080/api/tasks/<id>

# Invalid input
curl -X POST http://localhost:8080/api/tasks -H "Content-Type: application/json" -d '{"title":""}'
# {"detail":"Invalid request content.","status":400,"title":"Bad Request"}
```

## Use the published image

```bash
docker pull ghcr.io/ademtheengineer/devops:latest
```

## Deploy to Kubernetes

```bash
kind create cluster --config k8s/kind-config.yaml
docker build -t task-api:local .
kind load docker-image task-api:local --name devops
kubectl apply -k k8s
kubectl -n task-api rollout status deployment/task-api
bash scripts/smoke-test.sh
```

The API is then available on <http://localhost:8081/api/tasks>.

```bash
# Deploy the published image instead of the local one
kubectl -n task-api set image deployment/task-api task-api=ghcr.io/ademtheengineer/devops:latest
# Go back to the previous version
kubectl -n task-api rollout undo deployment/task-api
# Delete the cluster
kind delete cluster --name devops
```

The API runs as 2 replicas. Updates are rolling: a new pod must be ready before an old one stops.
Redis is a StatefulSet with a persistent volume, so tasks survive a pod restart.

## Observability

- **Metrics:** `/actuator/prometheus` exposes request count, response time and `tasks_added_total`.
  Grafana shows them, and Prometheus alerts when more than 5% of requests fail for 10 minutes.
- **Logs:** one JSON object per request, with method, path, status, duration and trace id.
- **Traces:** each request is a trace in Jaeger, including its Redis commands. Copy a `traceId`
  from the logs into Jaeger's search box to see that exact request.

```bash
docker compose logs api --no-log-prefix | grep "request completed"
```

## Security scans

```bash
bash scripts/sast.sh   # Semgrep: code, Dockerfile, Kubernetes manifests, workflow
bash scripts/dast.sh   # OWASP ZAP: attacks the API running in kind
```

Both fail on any finding and write their report to `reports/`.

The API has no authentication. It is a demo that only listens on localhost; add authentication
before exposing it.

## CI/CD

[`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml) runs on every pull request and on `main`:

1. **Build and test**, and **SAST**, in parallel.
2. Build the image, deploy it to a temporary kind cluster, run the smoke test, then **DAST**.
3. On `main` only, publish that same tested image to the GitHub Container Registry.

## Evidence

| What | File |
| --- | --- |
| Dashboard | [grafana-dashboard.png](docs/evidence/grafana-dashboard.png) |
| Trace | [jaeger-trace.png](docs/evidence/jaeger-trace.png) |
| Logs and metrics | [sample-logs.json](docs/evidence/sample-logs.json), [metrics-sample.txt](docs/evidence/metrics-sample.txt) |
| SAST | [before](docs/evidence/sast-semgrep-before.txt), [after the fixes](docs/evidence/sast-semgrep.txt) |
| DAST | [before](docs/evidence/dast-zap-before.txt), [after the fixes](docs/evidence/dast-zap.txt) |
| Kubernetes | [kubernetes.txt](docs/evidence/kubernetes.txt) |

The final report is in [docs/report.md](docs/report.md) ([PDF](docs/report.pdf)), and the slides are in
[docs/presentation.pptx](docs/presentation.pptx).
