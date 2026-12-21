package com.sentinelops.incident.service;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.entity.Incident.Status;
import com.sentinelops.incident.exception.InvalidStatusTransitionException;
import com.sentinelops.incident.exception.IncidentNotFoundException;
import com.sentinelops.incident.repository.IncidentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class IncidentServiceTest {
    @ParameterizedTest
    @CsvSource({
            "OPEN, OPEN, false", "OPEN, INVESTIGATING, true",
            "INVESTIGATING, INVESTIGATING, false", "INVESTIGATING, RESOLVED, true",
            "RESOLVED, RESOLVED, false", "RESOLVED, CLOSED, true",
            "CLOSED, CLOSED, false"
    })
    void onlyFlushesWhenStatusAdvances(Status current, Status requested, boolean changed) {
        IncidentRepository repository = mock(IncidentRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.findForStatusUpdate(id)).thenReturn(Optional.of(incidentAt(current)));

        IncidentResponse result = new IncidentService(repository).updateIncidentStatus(
                id, new UpdateIncidentStatusRequest(requested));

        assertEquals(requested, result.status());
        verify(repository, times(changed ? 1 : 0)).flush();
    }

    @ParameterizedTest
    @CsvSource({
            "OPEN, RESOLVED", "OPEN, CLOSED",
            "INVESTIGATING, OPEN", "INVESTIGATING, CLOSED",
            "RESOLVED, OPEN", "RESOLVED, INVESTIGATING",
            "CLOSED, OPEN", "CLOSED, INVESTIGATING", "CLOSED, RESOLVED"
    })
    void rejectsInvalidTransitionWithoutChangingIncident(Status current, Status requested) {
        IncidentRepository repository = mock(IncidentRepository.class);
        UUID id = UUID.randomUUID();
        Incident incident = incidentAt(current);
        when(repository.findForStatusUpdate(id)).thenReturn(Optional.of(incident));
        IncidentService service = new IncidentService(repository);

        assertThrows(InvalidStatusTransitionException.class, () ->
                service.updateIncidentStatus(id, new UpdateIncidentStatusRequest(requested)));
        assertEquals(current, incident.getStatus());
        verify(repository, never()).flush();
    }

    private static Incident incidentAt(Status current) {
        Incident incident = new Incident();
        for (Status step : List.of(Status.INVESTIGATING, Status.RESOLVED, Status.CLOSED)) {
            if (incident.getStatus() == current) {
                break;
            }
            incident.transitionTo(step);
        }
        return incident;
    }

    @Test
    void updateStatusKeepsIncidentDetailsAndReturnsFlushedTimestamp() {
        IncidentRepository repository = mock(IncidentRepository.class);
        IncidentService service = new IncidentService(repository);
        UUID id = UUID.randomUUID();
        Incident incident = spy(new Incident());
        incident.setTitle("Timeout");
        incident.setDescription("HTTP 504");
        incident.setServiceName("gateway");
        incident.setSeverity(Incident.Severity.HIGH);
        Instant created = Instant.parse("2026-12-12T07:30:00Z");
        Instant updated = created.plusSeconds(60);
        when(incident.getId()).thenReturn(id);
        when(incident.getCreatedAt()).thenReturn(created);
        when(incident.getUpdatedAt()).thenReturn(created);
        when(repository.findForStatusUpdate(id)).thenReturn(Optional.of(incident));
        doAnswer(call -> {
            assertEquals(Incident.Status.INVESTIGATING, incident.getStatus());
            when(incident.getUpdatedAt()).thenReturn(updated);
            return null;
        }).when(repository).flush();

        IncidentResponse result = service.updateIncidentStatus(id,
                new UpdateIncidentStatusRequest(Incident.Status.INVESTIGATING));

        assertEquals(new IncidentResponse(id, "Timeout", "HTTP 504", "gateway",
                Incident.Severity.HIGH, Incident.Status.INVESTIGATING, created, updated), result);
    }

    @Test
    void updateMissingIncidentStopsAfterLookup() {
        IncidentRepository repository = mock(IncidentRepository.class);
        IncidentService service = new IncidentService(repository);
        UUID id = UUID.randomUUID();
        when(repository.findForStatusUpdate(id)).thenReturn(Optional.empty());
        UpdateIncidentStatusRequest request = new UpdateIncidentStatusRequest(Incident.Status.INVESTIGATING);

        assertThrows(IncidentNotFoundException.class, () -> service.updateIncidentStatus(id, request));
        verify(repository).findForStatusUpdate(id);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void createMapsOnlyRequestFieldsBeforePersistence() {
        IncidentRepository repository = mock(IncidentRepository.class);
        IncidentService service = new IncidentService(repository);
        when(repository.save(any(Incident.class))).thenAnswer(call -> call.getArgument(0));
        CreateIncidentRequest request = new CreateIncidentRequest(
                "Timeout", "HTTP 504", "gateway", Incident.Severity.HIGH);

        service.createIncident(request);

        ArgumentCaptor<Incident> captor = ArgumentCaptor.forClass(Incident.class);
        verify(repository).save(captor.capture());
        Incident incident = captor.getValue();
        assertEquals(request.title(), incident.getTitle());
        assertEquals(request.description(), incident.getDescription());
        assertEquals(request.serviceName(), incident.getServiceName());
        assertEquals(request.severity(), incident.getSeverity());
        assertEquals(Incident.Status.OPEN, incident.getStatus());
        assertNull(incident.getId());
        assertNull(incident.getCreatedAt());
        assertNull(incident.getUpdatedAt());
    }

    @Test
    void createAndReadReturnAllPersistedFields() {
        IncidentRepository repository = mock(IncidentRepository.class);
        IncidentService service = new IncidentService(repository);
        CreateIncidentRequest input = new CreateIncidentRequest(
                "Payment failure", "HTTP 500", "payments", Incident.Severity.CRITICAL);
        Incident saved = mock(Incident.class);
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-12-12T07:30:00Z");
        Instant updated = created.plusSeconds(60);
        when(saved.getId()).thenReturn(id);
        when(saved.getTitle()).thenReturn("Payment failure");
        when(saved.getDescription()).thenReturn("HTTP 500");
        when(saved.getServiceName()).thenReturn("payments");
        when(saved.getSeverity()).thenReturn(Incident.Severity.CRITICAL);
        when(saved.getStatus()).thenReturn(Incident.Status.INVESTIGATING);
        when(saved.getCreatedAt()).thenReturn(created);
        when(saved.getUpdatedAt()).thenReturn(updated);
        when(repository.save(any(Incident.class))).thenReturn(saved);
        when(repository.findById(id)).thenReturn(Optional.of(saved));
        var page = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        when(repository.findAll(org.mockito.ArgumentMatchers.<Specification<Incident>>any(), eq(page)))
                .thenReturn(new PageImpl<>(List.of(saved), page, 11));

        IncidentResponse expected = new IncidentResponse(id, "Payment failure", "HTTP 500",
                "payments", Incident.Severity.CRITICAL, Incident.Status.INVESTIGATING,
                created, updated);
        assertEquals(expected, service.createIncident(input));
        assertEquals(expected, service.getIncidentById(id));
        var results = service.getIncidents(1, 10, "createdAt", Sort.Direction.DESC, null, null, null);
        assertEquals(List.of(expected), results.getContent());
        assertEquals(11, results.getTotalElements());
        assertEquals(2, results.getTotalPages());
    }
}
