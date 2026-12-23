# SentinelOps

An incident management and investigation platform for SRE and DevOps teams.

## Features

- Incident reporting, search, filtering, sorting and pagination
- Severity levels and a tracked incident lifecycle
- Local log analysis with evidence, possible causes and suggested checks
- Similar incident lookup and automatic investigation of critical incidents
- Admin and viewer access controls

## Architecture

The React dashboard communicates with a Spring Boot API. PostgreSQL stores incidents and their history. Kafka delivers investigation events to the processing pipeline. A private FastAPI service analyzes logs, Redis limits repeated analysis, and Qdrant supports similarity search.

## Run locally

Install Docker Desktop and ensure it is running. From the repository root, copy `.env.example` to `.env` if you do not already have one. Set a unique database password for a fresh installation. Keep an existing installation's database password and volume unchanged.

In PowerShell, run

```powershell
.\scripts\Initialize-Access.ps1
docker compose -f docker-compose.yml -f compose.full.yml up -d --build
```

Open http://127.0.0.1:4173 and enter the admin or viewer token from your private `.env` file. Admins can create and update incidents and run investigations. Viewers have read access.

## Verification

```powershell
node scripts/smoke.mjs
.\scripts\Test-Compose.ps1 -Build
```

The Compose test uses an isolated project and disposable database. The smoke test creates and removes a temporary incident in the running environment.

## Repository structure

- `backend/incident-service` — Spring Boot API and event processing
- `backend/ai-service` — local investigation service
- `frontend` — React dashboard
- `scripts` — local setup and verification
- `postman` — API request collections

## Security

Keep `.env`, database backups and access tokens private. The local token login is intended for development. Public deployment requires HTTPS, managed identity and a production security review. Cloud deployment is not configured in this repository.
