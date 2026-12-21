
package com.sentinelops.incident.controller;

import com.sentinelops.incident.dto.IncidentPageResponse;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.entity.Incident.Severity;
import com.sentinelops.incident.entity.Incident.Status;
import com.sentinelops.incident.service.IncidentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    // Create a new incident
    @PostMapping
    public ResponseEntity<IncidentResponse> createIncident(
            @Valid @RequestBody CreateIncidentRequest request) {

        IncidentResponse createdIncident =
                incidentService.createIncident(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdIncident);
    }

    @GetMapping
    public ResponseEntity<IncidentPageResponse> getIncidents(
            @RequestParam(required = false) Severity severity,
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) String title,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt")
            @Pattern(regexp = "createdAt|updatedAt|title|serviceName",
                    message = "Choose createdAt, updatedAt, title or serviceName") String sortBy,
            @RequestParam(defaultValue = "desc")
            @Pattern(regexp = "(?i)asc|desc", message = "Choose asc or desc") String sortDir) {
        var direction = Sort.Direction.fromString(sortDir);
        var results = incidentService.getIncidents(page, size, sortBy, direction, severity, status, title);
        return ResponseEntity.ok(IncidentPageResponse.from(results));
    }

    // Get an incident by ID
    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> getIncidentById(
            @PathVariable UUID id) {

        return ResponseEntity.ok(
                incidentService.getIncidentById(id)
        );
    }

    @GetMapping("/{id}/history")
    public List<Incident.Change> history(@PathVariable UUID id) {
        return incidentService.history(id);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<IncidentResponse> updateIncidentStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateIncidentStatusRequest request) {
        return ResponseEntity.ok(incidentService.updateIncidentStatus(id, request));
    }

    // Delete an incident
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteIncident(
            @PathVariable UUID id) {

        incidentService.deleteIncident(id);

        return ResponseEntity.noContent().build();
    }
}
