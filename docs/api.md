# SentinelOps HTTP API

Use the full local stack at `http://127.0.0.1:4173` or run the Java service directly at `http://127.0.0.1:8080`. Send the local token in the `Authorization: Bearer …` header. The admin token supports reads and writes. The viewer token supports reads. Missing or invalid credentials return 401. A viewer attempting to write gets 403.

| Method and path | Purpose | Success |
|---|---|---|
| GET /actuator/health | Public readiness check | 200 |
| GET /api/incidents | Paginated incident search | 200 |
| POST /api/incidents | Create an open incident | 201 |
| GET /api/incidents/{id} | Read an incident | 200 |
| PATCH /api/incidents/{id}/status | Advance the lifecycle or repeat the current status | 200 |
| GET /api/incidents/{id}/history | Read committed status changes | 200 |
| GET /api/incidents/{id}/investigations | Read up to 50 recent investigations | 200 |
| POST /api/incidents/{id}/investigations | Run a local investigation and persist findings | 200 |
| DELETE /api/incidents/{id} | Remove an incident and its PostgreSQL child records | 204 |

Create an incident using JSON with required `title`, `serviceName` and `severity`, and optional `description`. Severity is one of `LOW`, `MEDIUM`, `HIGH` or `CRITICAL`. The response includes the incident UUID and timestamps. In the full stack, critical incidents are queued automatically.

Search accepts `title`, `status`, `severity`, `page`, `size`, `sortBy` and `sortDir`. Pages start at zero. The size range is 1–100. The defaults are size 10 and newest created first. The response contains `content`, `page`, `size`, `totalElements` and `totalPages`.

The status body is `{"status":"INVESTIGATING"}`. An incident progresses from OPEN to INVESTIGATING to RESOLVED to CLOSED. A repeat request preserves the timestamp and adds no history row. A skipped or backward transition returns 409.

The investigation request accepts an optional `logs` string of up to 16,000 characters. Results include the investigation UUID, start time, state and findings. Findings report observed indicators, suggested causes, diagnostic checks, similar incident IDs and uncertainty. Raw log excerpts are excluded. An unavailable analyzer returns 503. An investigation already running for the incident may cause a 409.

Invalid path or query values and request validation return 400. A missing incident returns 404. Validation and lifecycle errors contain `timestamp`, `status`, `error`, `message`, `path` and `fieldErrors`.

Use the [local platform guide](local-platform.md) to start the services and run the smoke test.
