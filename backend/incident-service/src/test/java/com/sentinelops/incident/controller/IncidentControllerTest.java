package com.sentinelops.incident.controller;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.UpdateIncidentStatusRequest;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.exception.IncidentNotFoundException;
import com.sentinelops.incident.exception.GlobalExceptionHandler;
import com.sentinelops.incident.repository.IncidentRepository;
import com.sentinelops.incident.service.IncidentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IncidentControllerTest {
    private final IncidentService service = mock(IncidentService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new IncidentController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private static final String STATUS_PATH = "/api/incidents/{id}/status";
    private static final String INVESTIGATING = "{\"status\":\"INVESTIGATING\"}";

    @Test
    void skippingInvestigationReturnsConflict() throws Exception {
        IncidentRepository repository = mock(IncidentRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(java.util.Optional.of(new Incident()));
        IncidentController controller = new IncidentController(new IncidentService(repository));
        MockMvc client = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        client.perform(patch(STATUS_PATH, id).contentType(APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isConflict());
        verify(repository, never()).flush();
    }

    @Test
    void patchReturnsUpdatedIncident() throws Exception {
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-12-14T08:00:00Z");
        UpdateIncidentStatusRequest update = new UpdateIncidentStatusRequest(Incident.Status.INVESTIGATING);
        when(service.updateIncidentStatus(id, update)).thenReturn(new IncidentResponse(
                id, "Timeout", "HTTP 504", "gateway", Incident.Severity.HIGH,
                Incident.Status.INVESTIGATING, created, created.plusSeconds(60)));

        mvc.perform(patch(STATUS_PATH, id).contentType(APPLICATION_JSON).content(INVESTIGATING))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("INVESTIGATING"))
                .andExpect(jsonPath("$.title").value("Timeout"));
        verify(service).updateIncidentStatus(id, update);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}"})
    void patchRequiresStatus(String json) throws Exception {
        mvc.perform(patch(STATUS_PATH, UUID.randomUUID()).contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").value("Status is required"));
        verifyNoInteractions(service);
    }

    @Test
    void patchRejectsUnknownStatus() throws Exception {
        mvc.perform(patch(STATUS_PATH, UUID.randomUUID()).contentType(APPLICATION_JSON)
                        .content("{\"status\":\"PENDING\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status")
                        .value("Status must be one of [OPEN, INVESTIGATING, RESOLVED, CLOSED]"));
        verifyNoInteractions(service);
    }

    @Test
    void patchRejectsInvalidId() throws Exception {
        mvc.perform(patch(STATUS_PATH, "abc").contentType(APPLICATION_JSON).content(INVESTIGATING))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.id").value("Incident ID must be a valid UUID"));
        verifyNoInteractions(service);
    }

    @Test
    void patchMissingIncidentReturnsNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.updateIncidentStatus(eq(id), any())).thenThrow(new IncidentNotFoundException(id));
        mvc.perform(patch(STATUS_PATH, id).contentType(APPLICATION_JSON).content(INVESTIGATING))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Incident not found: " + id));
    }

    private static String body(String title, String description, String serviceName, String severity) {
        return """
                {"title":"%s","description":"%s","serviceName":"%s","severity":%s}
                """.formatted(title, description, serviceName, severity);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "DELETE"})
    void missingIncidentReturnsNotFound(String method) throws Exception {
        IncidentRepository repository = mock(IncidentRepository.class);
        IncidentController controller = new IncidentController(new IncidentService(repository));
        MockMvc client = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        UUID id = UUID.randomUUID();
        String path = "/api/incidents/" + id;

        client.perform(request(HttpMethod.valueOf(method), path))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Incident not found: " + id))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
        verify(repository, never()).deleteById(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "DELETE"})
    void rejectsInvalidIncidentId(String method) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), "/api/incidents/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/incidents/abc"))
                .andExpect(jsonPath("$.fieldErrors.id").value("Incident ID must be a valid UUID"));
        verifyNoInteractions(service);
    }

    @Test
    void explainsUnknownSeverity() throws Exception {
        mvc.perform(post("/api/incidents").contentType(APPLICATION_JSON)
                        .content(body("Timeout", "", "api", "\"SUPER_HIGH\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid severity"))
                .andExpect(jsonPath("$.fieldErrors.severity")
                        .value("Severity must be one of [LOW, MEDIUM, HIGH, CRITICAL]"));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mvc.perform(post("/api/incidents").contentType(APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Malformed or unreadable JSON request body"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
        verifyNoInteractions(service);
    }

    static Stream<String> invalidRequests() {
        return Stream.of(
                body("   ", "", "api", "\"HIGH\""),
                body("a".repeat(201), "", "api", "\"HIGH\""),
                body("Timeout", "a".repeat(5001), "api", "\"HIGH\""),
                body("Timeout", "", "  ", "\"HIGH\""),
                body("Timeout", "", "api", "null"));
    }

    @ParameterizedTest(name = "Invalid request {index}")
    @MethodSource("invalidRequests")
    void rejectsInvalidInputBeforeCallingService(String json) throws Exception {
        mvc.perform(post("/api/incidents").contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(result -> assertInstanceOf(MethodArgumentNotValidException.class,
                        result.getResolvedException()));
        verifyNoInteractions(service);
    }

    @Test
    void returnsMessagesForAllInvalidFields() throws Exception {
        mvc.perform(post("/api/incidents").contentType(APPLICATION_JSON)
                        .content(body("", "", " ", "null")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.message").value("Invalid request data"))
                .andExpect(jsonPath("$.path").value("/api/incidents"))
                .andExpect(jsonPath("$.fieldErrors.title").value("Title is required"))
                .andExpect(jsonPath("$.fieldErrors.serviceName").value("Service name is required"))
                .andExpect(jsonPath("$.fieldErrors.severity").value("Severity is required"));
        verifyNoInteractions(service);
    }

    @Test
    void acceptsMaximumLengths() throws Exception {
        String title = "a".repeat(200);
        String description = "b".repeat(5000);
        mvc.perform(post("/api/incidents").contentType(APPLICATION_JSON)
                        .content(body(title, description, "api", "\"HIGH\"")))
                .andExpect(status().isCreated());
        verify(service).createIncident(new CreateIncidentRequest(title, description, "api", Incident.Severity.HIGH));
    }
}
