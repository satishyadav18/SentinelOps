# Complete practice source through Step 7A

[Return to the rebuild lessons](from-zero.md) · [Read the code walkthrough](incident-service-guide.md)

Paths start at the practice project root. Use the generated wrapper scripts or the companion ZIP. The Java and test files match the project. The practice configuration uses a separate Compose project, a local environment variable, PostgreSQL port 5433 and HTTP port 8081. Do not paste these settings into the original instance.

## 01 • .gitignore

`.gitignore`

~~~text
# Java
target/
*.class
*.jar

# Python
venv/
.venv/
__pycache__/
*.py[cod]
.pytest_cache/

# Environment variables and secrets
.env
.env.*
!.env.example

# IDE
.vscode/
.idea/

# Logs
*.log

# OS
.DS_Store
Thumbs.db

# Node
node_modules/
dist/
build/
~~~

## 02 • docker-compose.yml

`docker-compose.yml`

~~~yaml
name: sentinelops-practice

services:
  postgres:
    image: postgres:18
    restart: unless-stopped

    environment:
      POSTGRES_DB: sentinelops
      POSTGRES_USER: sentinel_user
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:?Set POSTGRES_PASSWORD in .env}

    ports:
      - "127.0.0.1:5433:5432"

    volumes:
      - postgres_data:/var/lib/postgresql

    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U sentinel_user -d sentinelops"]
      interval: 10s
      timeout: 5s
      retries: 5

volumes:
  postgres_data:
~~~

## 03 • pom.xml

`backend/incident-service/pom.xml`

~~~xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
	xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
	<modelVersion>4.0.0</modelVersion>
	<parent>
		<groupId>org.springframework.boot</groupId>
		<artifactId>spring-boot-starter-parent</artifactId>
		<version>4.2.0</version>
		<relativePath/> <!-- lookup parent from repository -->
	</parent>
	<groupId>com.sentinelops</groupId>
	<artifactId>incident-service</artifactId>
	<version>0.0.1-SNAPSHOT</version>
	<name/>
	<description/>
	<url/>
	<licenses>
		<license/>
	</licenses>
	<developers>
		<developer/>
	</developers>
	<scm>
		<connection/>
		<developerConnection/>
		<tag/>
		<url/>
	</scm>
	<properties>
		<java.version>25</java.version>
	</properties>
	<dependencies>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-actuator</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-data-jpa</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-validation</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc</artifactId>
		</dependency>

		<dependency>
			<groupId>org.postgresql</groupId>
			<artifactId>postgresql</artifactId>
			<scope>runtime</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-actuator-test</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-data-jpa-test</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-validation-test</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc-test</artifactId>
			<scope>test</scope>
		</dependency>
	</dependencies>

	<build>
		<plugins>
			<plugin>
				<groupId>org.springframework.boot</groupId>
				<artifactId>spring-boot-maven-plugin</artifactId>
				<configuration>
					<jvmArguments>-Duser.timezone=Asia/Kolkata</jvmArguments>
				</configuration>
			</plugin>
		</plugins>
	</build>

</project>
~~~

## 04 • maven-wrapper.properties

`backend/incident-service/.mvn/wrapper/maven-wrapper.properties`

~~~properties
wrapperVersion=3.3.4
distributionType=only-script
distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.2/apache-maven-3.10.2-bin.zip
~~~

## 05 • application.properties

`backend/incident-service/src/main/resources/application.properties`

~~~properties
server.port=8081
server.address=127.0.0.1
spring.application.name=incident-service

# PostgreSQL Configuration
spring.datasource.url=jdbc:postgresql://127.0.0.1:5433/sentinelops
spring.datasource.username=sentinel_user
spring.datasource.password=${POSTGRES_PASSWORD}

# JPA / Hibernate Configuration
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.open-in-view=false
~~~

## 06 • IncidentServiceApplication.java

`backend/incident-service/src/main/java/com/sentinelops/incident/IncidentServiceApplication.java`

~~~java

package com.sentinelops.incident;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class IncidentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IncidentServiceApplication.class, args);
    }

}
~~~

## 07 • Incident.java

`backend/incident-service/src/main/java/com/sentinelops/incident/entity/Incident.java`

~~~java

package com.sentinelops.incident.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents")
public class Incident {

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }

    public enum Status {
        OPEN, INVESTIGATING, RESOLVED, CLOSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private String serviceName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public Incident() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
~~~

## 08 • IncidentRepository.java

`backend/incident-service/src/main/java/com/sentinelops/incident/repository/IncidentRepository.java`

~~~java

package com.sentinelops.incident.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sentinelops.incident.entity.Incident;

public interface IncidentRepository
        extends JpaRepository<Incident, UUID> {

}
~~~

## 09 • CreateIncidentRequest.java

`backend/incident-service/src/main/java/com/sentinelops/incident/dto/CreateIncidentRequest.java`

~~~java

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
~~~

## 10 • IncidentResponse.java

`backend/incident-service/src/main/java/com/sentinelops/incident/dto/IncidentResponse.java`

~~~java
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
~~~

## 11 • IncidentNotFoundException.java

`backend/incident-service/src/main/java/com/sentinelops/incident/exception/IncidentNotFoundException.java`

~~~java
package com.sentinelops.incident.exception;

import java.util.UUID;

public class IncidentNotFoundException extends RuntimeException {
    public IncidentNotFoundException(UUID id) {
        super("Incident not found: " + id);
    }
}
~~~

## 12 • IncidentService.java

`backend/incident-service/src/main/java/com/sentinelops/incident/service/IncidentService.java`

~~~java

package com.sentinelops.incident.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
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
        return incidentRepository.findById(id)
                .map(IncidentService::toResponse)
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
~~~

## 13 • IncidentController.java

`backend/incident-service/src/main/java/com/sentinelops/incident/controller/IncidentController.java`

~~~java

package com.sentinelops.incident.controller;

import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.dto.CreateIncidentRequest;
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

    // Delete an incident
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteIncident(
            @PathVariable UUID id) {

        incidentService.deleteIncident(id);

        return ResponseEntity.noContent().build();
    }
}
~~~

## 14 • GlobalExceptionHandler.java

`backend/incident-service/src/main/java/com/sentinelops/incident/exception/GlobalExceptionHandler.java`

~~~java
package com.sentinelops.incident.exception;

import com.sentinelops.incident.entity.Incident;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.exc.InvalidFormatException;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String message,
            String path,
            Map<String, String> fieldErrors
    ) {}

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        String message = exception.getRequiredType() == UUID.class
                ? "Incident ID must be a valid UUID"
                : "Invalid request parameter";
        return badRequest(request, message, Map.of(exception.getName(), message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        if (exception.getCause() instanceof InvalidFormatException format
                && format.getTargetType() == Incident.Severity.class) {
            String allowed = Arrays.toString(Incident.Severity.values());
            return badRequest(request, "Invalid severity",
                    Map.of("severity", "Severity must be one of " + allowed));
        }
        return badRequest(request, "Malformed or unreadable JSON request body", Map.of());
    }

    private ResponseEntity<ApiErrorResponse> badRequest(
            HttpServletRequest request, String message, Map<String, String> fields) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                Instant.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), fields));
    }

    @ExceptionHandler(IncidentNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleIncidentNotFound(
            IncidentNotFoundException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.NOT_FOUND;
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                Map.of()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (var error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }

        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation Failed",
                "Invalid request data",
                request.getRequestURI(),
                fieldErrors
        ));
    }
}
~~~

## 15 • UpdateIncidentStatusRequest.java

`backend/incident-service/src/main/java/com/sentinelops/incident/dto/UpdateIncidentStatusRequest.java`

~~~java
package com.sentinelops.incident.dto;

import com.sentinelops.incident.entity.Incident;
import jakarta.validation.constraints.NotNull;

public record UpdateIncidentStatusRequest(
    @NotNull(message = "Status is required")
    Incident.Status status
) {}
~~~

## 16 • IncidentControllerTest.java

`backend/incident-service/src/test/java/com/sentinelops/incident/controller/IncidentControllerTest.java`

~~~java
package com.sentinelops.incident.controller;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.entity.Incident;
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

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IncidentControllerTest {
    private final IncidentService service = mock(IncidentService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new IncidentController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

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
~~~

## 17 • IncidentServiceApplicationTests.java

`backend/incident-service/src/test/java/com/sentinelops/incident/IncidentServiceApplicationTests.java`

~~~java
package com.sentinelops.incident;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class IncidentServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
~~~

## 18 • IncidentServiceTest.java

`backend/incident-service/src/test/java/com/sentinelops/incident/service/IncidentServiceTest.java`

~~~java
package com.sentinelops.incident.service;

import com.sentinelops.incident.dto.CreateIncidentRequest;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.repository.IncidentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class IncidentServiceTest {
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
        when(repository.findAll()).thenReturn(List.of(saved));

        IncidentResponse expected = new IncidentResponse(id, "Payment failure", "HTTP 500",
                "payments", Incident.Severity.CRITICAL, Incident.Status.INVESTIGATING,
                created, updated);
        assertEquals(expected, service.createIncident(input));
        assertEquals(expected, service.getIncidentById(id));
        assertEquals(List.of(expected), service.getAllIncidents());
    }
}
~~~
