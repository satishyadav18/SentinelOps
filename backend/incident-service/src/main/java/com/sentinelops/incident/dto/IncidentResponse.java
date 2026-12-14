package com.sentinelops.incident.dto;

import com.sentinelops.incident.entity.Incident;
import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
    UUID id,
    String title,
    String description,
    String serviceName,
    Incident.Severity severity,
    Incident.Status status,
    Instant createdAt,
    Instant updatedAt
) {}
