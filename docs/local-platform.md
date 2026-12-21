# Run SentinelOps locally

This stack uses the existing PostgreSQL volume with the incident service, private FastAPI analyzer, Kafka, Redis, Qdrant and React dashboard. Start at the repository root with Docker Desktop running.

```powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
# For a fresh installation, set a unique POSTGRES_PASSWORD in .env.
# On an existing checkout, keep the existing .env and database volume.
.\scripts\Initialize-Access.ps1
docker compose -f docker-compose.yml -f compose.full.yml up -d --build
```

If .env already exists, skip the copy. Open [the dashboard](http://127.0.0.1:4173) and enter the admin or viewer token from .env privately. Admins can create incidents, move them through the lifecycle and run investigations. Viewers can read the incident register and findings. The browser holds the access token in memory until sign-out or reload. Use a protected local machine for this token-based development login. A public deployment requires managed identity or an identity provider, transport encryption and a separate production security review.

```powershell
node scripts/smoke.mjs
```

To exercise the same stack with disposable credentials and an isolated database, run `.\scripts\Test-Compose.ps1 -Build` from the root. The test uses a random Docker project name and dashboard port, publishes no PostgreSQL port, and removes only that project's containers and volumes. It submits a malformed synthetic Kafka message and checks the dead-letter topic. Omit `-Build` to use the existing application images.

The smoke test creates a temporary incident and removes its PostgreSQL record after verification. Qdrant keeps local similarity vectors keyed by incident ID in its own volume. The analyzer uses deterministic diagnostic rules by default. A supported local Ollama server can optionally rank those rules in a native run. No paid model account is needed. Findings label suggested causes as unconfirmed and do not run commands. Raw log excerpts are processed in memory and excluded from findings. Qdrant receives vectors based on the incident title and detected categories and metadata limited to the service name and severity.

## What happens when you create a critical incident

PostgreSQL records the incident and an outbox entry in the same transaction. When the events profile starts, the Java service publishes the incident ID and stable investigation ID to Kafka and marks the outbox entry as sent after acknowledgment. The consumer uses the investigation ID to deduplicate results. Kafka retries delivery failures twice, then sends the event to the dead-letter topic. The Java service transfers the investigation to the private Python endpoint and saves its findings. Redis limits repeated analysis of the same incident. PostgreSQL remains the source of truth for lifecycle state and saved findings.

Kafka runs as the image's unprivileged user. Its named volume mounts at `/var/lib/kafka/data`, which the image prepares for that user before startup.

The status history table stores changes made after this feature was enabled. Older incidents may have an empty history. Deleting an incident removes its PostgreSQL history and investigations via foreign keys.

## Database credential incident

The exposed PostgreSQL password was rotated. The old password was rejected by a connection requiring SCRAM. The replacement is in the ignored .env file. The original incident records matched a verified offline backup after rotation. Only loopback ports are published. The historical credential still exists in published Git history and is invalid for this PostgreSQL role. Rewrite that history only after coordinating with anyone who uses the repository. Rotate the old value anywhere else it was reused.

The Gitleaks configuration includes checks for literal credentials and credential fallbacks. To enable the local scanner on another checkout, run `git config --local core.hooksPath .githooks`. The hook uses Docker. The GitHub Actions workflow scans the current source and runs the Java suite, Python tests and frontend build.

## Azure deployment boundary

The local stack is the free development option. Azure eligibility and any credits depend on the account. Container Apps alone does not cover storage, a managed database, a registry or a managed event broker. Confirm current subscription terms and estimate the entire stack before provisioning. Retain the local deployment for demos while cloud access and budget are pending. [Azure account options](https://azure.microsoft.com/en-us/pricing/purchase-options/azure-account) · [Container Apps pricing](https://azure.microsoft.com/en-us/pricing/details/container-apps/)
