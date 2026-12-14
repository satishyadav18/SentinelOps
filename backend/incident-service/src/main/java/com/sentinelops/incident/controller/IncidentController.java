
package com.sentinelops.incident.controller;

import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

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

    // Get all incidents
    @GetMapping
    public ResponseEntity<List<IncidentResponse>> getAllIncidents() {

        return ResponseEntity.ok(
                incidentService.getAllIncidents()
        );
    }

    // Get an incident by ID
    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> getIncidentById(
            @PathVariable UUID id) {

        return ResponseEntity.ok(
                incidentService.getIncidentById(id)
        );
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
