
package com.sentinelops.incident.service;

import java.util.UUID;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.exception.IncidentNotFoundException;
import com.sentinelops.incident.repository.IncidentRepository;
import com.sentinelops.incident.specification.IncidentSpecifications;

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

    public Page<IncidentResponse> getIncidents(int page, int size, String sortBy,
                                               Sort.Direction direction, Incident.Severity severity,
                                               Incident.Status status, String title) {
        // Break ties consistently when several incidents share the same sort value.
        var request = PageRequest.of(page, size, Sort.by(direction, sortBy, "id"));
        Specification<Incident> filters = Specification.allOf(
                IncidentSpecifications.hasSeverity(severity),
                IncidentSpecifications.hasStatus(status),
                IncidentSpecifications.titleContains(title)
        );
        return incidentRepository.findAll(filters, request).map(IncidentService::toResponse);
    }

    @Transactional(readOnly = true)
    public List<Incident.Change> history(UUID id) {
        return findIncident(id).getHistory();
    }

    public IncidentResponse getIncidentById(UUID id) {
        return toResponse(findIncident(id));
    }

    @Transactional
    public IncidentResponse updateIncidentStatus(UUID id, UpdateIncidentStatusRequest request) {
        Incident incident = incidentRepository.findForStatusUpdate(id)
                .orElseThrow(() -> new IncidentNotFoundException(id));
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
