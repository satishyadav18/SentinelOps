
package com.sentinelops.incident.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.exception.IncidentNotFoundException;
import com.sentinelops.incident.repository.IncidentRepository;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    public IncidentResponse createIncident(CreateIncidentRequest request) {
        Incident incident = new Incident();
        incident.setTitle(request.title());
        incident.setDescription(request.description());
        incident.setServiceName(request.serviceName());
        incident.setSeverity(request.severity());

        return toResponse(incidentRepository.save(incident));
    }

    public List<IncidentResponse> getAllIncidents() {
        return incidentRepository.findAll().stream()
                .map(IncidentService::toResponse)
                .toList();
    }

    public IncidentResponse getIncidentById(UUID id) {
        return toResponse(findIncident(id));
    }

    @Transactional
    public IncidentResponse updateIncidentStatus(UUID id, UpdateIncidentStatusRequest request) {
        Incident incident = findIncident(id);
        if (incident.transitionTo(request.status())) {
            // Run @PreUpdate before copying updatedAt into the response.
            incidentRepository.flush();
        }
        return toResponse(incident);
    }

    private Incident findIncident(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new IncidentNotFoundException(id));
    }

    private static IncidentResponse toResponse(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getServiceName(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getCreatedAt(),
                incident.getUpdatedAt()
        );
    }

    public void deleteIncident(UUID id) {
        if (!incidentRepository.existsById(id)) {
            throw new IncidentNotFoundException(id);
        }

        incidentRepository.deleteById(id);
    }
}
