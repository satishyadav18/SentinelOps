# SentinelOps

AI-Powered SRE & Incident Intelligence Platform

## Overview

SentinelOps is an intelligent incident management platform
designed to monitor applications, detect operational failures,
analyze logs, and assist engineers in identifying potential
root causes.

## Technology Stack

- Java Spring Boot - Incident Management Backend
- Python FastAPI - AI Investigation Service
- React - Monitoring Dashboard
- PostgreSQL - Relational Database
- Docker - Containerization
- AWS and Azure - Cloud Infrastructure

## Architecture

The Java service manages incidents and application data.
The Python service handles AI-powered investigation and analysis.
PostgreSQL stores persistent application data.

## Project Structure

SentinelOps/
├── backend/
│   ├── incident-service/
│   └── ai-service/
├── frontend/
├── infrastructure/
├── docs/
├── scripts/
├── docker-compose.yml
└── README.md

## Current Development Status

The local platform runs the React dashboard, Java API, PostgreSQL, FastAPI analyzer, Kafka, Redis and Qdrant. See the [local platform guide](docs/local-platform.md) for startup, access tokens, architecture and a full-stack smoke test.

See the [HTTP API reference](docs/api.md) for the current endpoint contract.

For a fresh clone, copy `.env.example` to `.env` in the repository root and replace the placeholder with a unique database password before starting PostgreSQL. Keep `.env` private. For an existing volume, use the password already configured for the database role. Changing the file alone does not rotate that password.

Run these commands from the repository root in Windows CMD with Docker Desktop and JDK 25 installed.

```cmd
docker compose up -d postgres
docker compose ps
cd backend\incident-service
mvnw.cmd spring-boot:run
```

Before sending API requests, run `scripts/Initialize-Access.ps1` in PowerShell from the root. Set the private Postman variable `SENTINELOPS_ADMIN_TOKEN` to the admin token from .env. The [Postman lifecycle collection](postman/SentinelOps-Step-7D.postman_collection.json) creates and deletes a temporary incident when run in order.

1. [Build SentinelOps from an empty folder](docs/from-zero.md) — Windows setup, Git, Docker, Spring Initializr and guided exercises.
2. [Understand the Spring Boot code](docs/incident-service-guide.md) — development history, annotations, data flow and Postman checks through Step 7A.
3. [Complete practice source listings](docs/step-7a-source.md) — configuration and Java files in build order.

- [x] Repository initialized
- [x] Docker environment verified
- [x] Initial project structure created
- [x] PostgreSQL configured
- [x] Spring Boot Incident Service foundation
- [x] Local FastAPI investigation service
- [x] Incident creation, listing, retrieval and deletion with validation and error handling
- [x] Status update request DTO
- [x] Step 7B — [Transactional status update service](backend/incident-service/src/main/java/com/sentinelops/incident/service/IncidentService.java)
- [x] Step 7C — `PATCH /api/incidents/{id}/status` accepts `{"status":"INVESTIGATING"}` and returns the updated incident with HTTP 200.
- [x] Step 7D — Status advances one step at a time through OPEN → INVESTIGATING → RESOLVED → CLOSED. Repeating the current status returns 200 without changing timestamps. Skipping or reversing a step returns 409 Conflict.
- [x] Step 7E — A blocked transition returns HTTP 409 with the current and requested statuses in `message`. For example, `Cannot change incident status from INVESTIGATING to CLOSED`. The status name is valid, so `fieldErrors` is empty. An unknown status name still returns HTTP 400.
- [x] Step 7F — [Lifecycle integration tests](backend/incident-service/src/test/java/com/sentinelops/incident/IncidentLifecycleIntegrationTest.java) verify committed status and timestamps through HTTP and PostgreSQL.
- [x] Local investigation pipeline with PostgreSQL, Kafka, Redis and Qdrant
- [x] Incident listing, reporting, filtering, status history and investigations in the React dashboard
- [ ] Cloud deployment

## Step 8A — Paginated incident list

`GET /api/incidents?page=0&size=10` returns the newest ten incidents by default. Pages start at zero. Size must be between 1 and 100. Invalid parameters return HTTP 400 and a field message. Rows are ordered by creation time descending, then ID descending to break ties.

**Client change** — The list endpoint now returns an object even when you omit both parameters. Replace `data.map(...)` with `data.content.map(...)`. The Step 7A handbook shows the earlier array format. The single-incident endpoint is unchanged.

| Response field | Meaning |
|---|---|
| content | Incidents on this page. Empty when the page is past the last result. |
| page | Zero-based page number |
| size | Requested maximum number of incidents on a page |
| totalElements | Number of incidents across all pages |
| totalPages | Number of pages for this size |

For 23 incidents and size 10, pages 0, 1 and 2 contain 10, 10 and 3 incidents. A client can enable Next when `page + 1 < totalPages`. New inserts between requests can shift page boundaries.

## Step 8B — Dynamic sorting

Use `GET /api/incidents?page=0&size=10&sortBy=title&sortDir=asc` to read the first ten incidents in ascending title order. PostgreSQL orders the whole result before selecting a page. Keep the same sort parameters when moving between pages.

| Parameter | Accepted values | Default |
|---|---|---|
| `sortBy` | `createdAt`, `updatedAt`, `title`, `serviceName` (case-sensitive) | `createdAt` |
| `sortDir` | `asc` or `desc` (case-insensitive) | `desc` |

For oldest first, use `?sortDir=asc`. For recently updated incidents, use `?sortBy=updatedAt`. Equal values are ordered by ID in the same direction. Unsupported values return HTTP 400 with the parameter name in `fieldErrors`.

## Step 8C — Filter by severity

Use `GET /api/incidents?severity=CRITICAL` for critical incidents. Omit `severity` to include all levels. Use one uppercase value from `LOW`, `MEDIUM`, `HIGH` or `CRITICAL`. An unknown value returns HTTP 400 with guidance in `fieldErrors.severity`.

For the five most recently updated high-severity incidents, use `GET /api/incidents?severity=HIGH&sortBy=updatedAt&sortDir=desc&page=0&size=5`. The filter applies before pagination, so `totalElements` and `totalPages` describe the matching incidents. No matches yields HTTP 200 with empty `content` and zero totals.

## Step 8D — Filter by status

Use `GET /api/incidents?status=INVESTIGATING` to list incidents under investigation across all severity levels. Use one uppercase status from `OPEN`, `INVESTIGATING`, `RESOLVED` or `CLOSED`. Unknown values return HTTP 400 with a message in `fieldErrors.status`.

For the five most recently updated open incidents of high severity, request `GET /api/incidents?status=OPEN&severity=HIGH&sortBy=updatedAt&sortDir=desc&page=0&size=5`. Both conditions must match. Page totals count only matching rows. Omit either parameter to remove that restriction.

## Step 8E — Search incident titles

`GET /api/incidents?title=pay` matches titles such as “Payment failure” and “Delayed PAYOUT”. The search ignores case and leading or trailing spaces in the search term. A missing or blank title leaves the other filters in place. Percent and underscore are literal characters. Encode a percent sign as `%25` in a URL.

Use `GET /api/incidents?title=payment&severity=HIGH&status=OPEN&sortBy=createdAt&sortDir=desc&page=0&size=5` for the five newest open, high-severity incidents with “payment” anywhere in the title. The database applies all supplied filters before counting and paging. No matches returns HTTP 200 with empty `content` and zero totals.

## Step 8F — Combine optional filters with JPA Specifications

Each method in [IncidentSpecifications](backend/incident-service/src/main/java/com/sentinelops/incident/specification/IncidentSpecifications.java) describes one database condition. For example, in `GET /api/incidents?title=payment&status=OPEN`, the missing severity contributes no restriction. The service combines the title and status conditions with `Specification.allOf`, which requires both to match.

The repository inherits `findAll(filters, request)` from `JpaSpecificationExecutor`. Spring Data uses the same conditions for the page and its totals. The three optional filters cover eight combinations, including a request with no filters. The API parameters and response format remain unchanged.

## Run the lifecycle tests

Use a development database only. The tests use the configured PostgreSQL database, start a temporary HTTP server on a random localhost port and create a uniquely named incident per test. Each test removes its own row after it runs. No separately running Java server is required.

```cmd
docker compose up -d postgres
cd backend\incident-service
mvnw.cmd -Dtest=IncidentLifecycleIntegrationTest test
```

Run `mvnw.cmd test` from the same service directory for the full suite. A successful PATCH response tells us what the API returned. The tests also read the database directly to verify each forward transition, unchanged timestamps after a retry and unchanged state after a rejected transition.
