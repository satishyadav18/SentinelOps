
# SentinelOps Architecture

## Overview

SentinelOps is an AI-powered incident intelligence platform
that helps engineers investigate application failures.

## Core Services

### Incident Service
- Technology: Java and Spring Boot
- Responsible for incident management
- Exposes REST APIs
- Manages applications and incident records

### AI Service
- Technology: Python and FastAPI
- Responsible for log analysis
- Generates root-cause hypotheses
- Integrates with LLMs and retrieval systems

### Database
- Technology: PostgreSQL
- Stores incidents, applications, users and metadata

## Communication

Initially, services communicate using REST APIs.

Kafka will be introduced later for asynchronous
event processing.

## Future Components

- React dashboard
- Redis caching
- Kafka event streaming
- Qdrant vector database
- LLM-powered investigation
- AWS and Azure deployment
