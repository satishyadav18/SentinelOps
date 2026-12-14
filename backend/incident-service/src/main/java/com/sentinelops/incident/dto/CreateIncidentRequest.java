
package com.sentinelops.incident.dto;

import com.sentinelops.incident.entity.Incident;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateIncidentRequest(

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    String title,

    @Size(max = 5000, message = "Description cannot exceed 5000 characters")
    String description,

    @NotBlank(message = "Service name is required")
    String serviceName,

    @NotNull(message = "Severity is required")
    Incident.Severity severity

) {}
