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

- [x] Repository initialized
- [x] Docker environment verified
- [x] Initial project structure created
- [ ] PostgreSQL configured
- [ ] Spring Boot service implemented
- [ ] FastAPI service implemented
- [ ] Incident management APIs
- [ ] AI investigation pipeline
- [ ] Frontend dashboard
- [ ] Cloud deployment