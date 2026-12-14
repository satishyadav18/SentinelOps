package com.sentinelops.incident.dto;

import com.sentinelops.incident.entity.Incident;
import jakarta.validation.constraints.NotNull;

public record UpdateIncidentStatusRequest(
    @NotNull(message = "Status is required")
    Incident.Status status
) {}
