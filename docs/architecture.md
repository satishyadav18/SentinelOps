
# SentinelOps architecture

## Overview

SentinelOps is an AI-powered incident intelligence platform
that helps engineers investigate application failures.

## Core services

### Incident Service
- Spring Boot exposes incident lifecycle, search, history and investigation APIs.
- PostgreSQL stores incident records, status history, findings and the event outbox.
- The Java service enforces lifecycle rules and admin or viewer access.

### Investigation service

- FastAPI classifies observed error signals and suggests checks using local rules.
- Qdrant retrieves similar incident vectors. Redis limits repeated analysis.
- A native Ollama model can optionally rank detected categories. The default requires no model download or external account.

### Dashboard

React and TypeScript provide incident reporting, filters, status updates, history and investigation results. The Compose gateway serves the dashboard and forwards API requests over a private network.

## Communication

Critical incidents add an outbox record in the same PostgreSQL transaction as creation. The Java relay publishes the incident ID to Kafka. Its consumer calls the private FastAPI endpoint and stores the returned findings. Manual investigations use the same endpoint and persistence path.

The [local platform guide](local-platform.md) covers startup, integration tests and cloud deployment limits. The [HTTP API reference](api.md) lists the public endpoints.
