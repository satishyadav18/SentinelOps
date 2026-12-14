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

For a fresh clone, copy `.env.example` to `.env` in the repository root and replace the placeholder with a unique database password before starting PostgreSQL. Keep `.env` private. For an existing volume, use the password already configured for the database role. Changing the file alone does not rotate that password.

Run these commands from the repository root in Windows CMD with Docker Desktop and JDK 25 installed.

```cmd
docker compose up -d postgres
docker compose ps
cd backend\incident-service
mvnw.cmd spring-boot:run
```

Once PostgreSQL is healthy and the service has started, try `GET http://localhost:8080/api/incidents`. The [Postman lifecycle collection](postman/SentinelOps-Step-7D.postman_collection.json) creates and deletes a temporary incident when run in order.

1. [Build SentinelOps from an empty folder](docs/from-zero.md) — Windows setup, Git, Docker, Spring Initializr and guided exercises.
2. [Understand the Spring Boot code](docs/incident-service-guide.md) — development history, annotations, data flow and Postman checks through Step 7A.
3. [Complete practice source listings](docs/step-7a-source.md) — configuration and Java files in build order.

- [x] Repository initialized
- [x] Docker environment verified
- [x] Initial project structure created
- [x] PostgreSQL configured
- [x] Spring Boot Incident Service foundation
- [ ] FastAPI service implemented
- [x] Incident creation, listing, retrieval and deletion with validation and error handling
- [x] Status update request DTO
- [x] Step 7B — [Transactional status update service](backend/incident-service/src/main/java/com/sentinelops/incident/service/IncidentService.java)
- [x] Step 7C — `PATCH /api/incidents/{id}/status` accepts `{"status":"INVESTIGATING"}` and returns the updated incident with HTTP 200.
- [x] Step 7D — Status advances one step at a time through OPEN → INVESTIGATING → RESOLVED → CLOSED. Repeating the current status returns 200 without changing timestamps. Skipping or reversing a step returns 409 Conflict.
- [ ] Step 7E — Structured error details for status conflicts
- [ ] AI investigation pipeline
- [ ] Frontend dashboard
- [ ] Cloud deployment
