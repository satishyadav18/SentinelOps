# SentinelOps beginner’s guide to Spring Boot

**Checkpoint • 14 December 2026 • through Step 7A**

Starting with an empty folder? Begin with [installation and the step-by-step rebuild](from-zero.md). Use the [complete practice source listings](step-7a-source.md) alongside this walkthrough. The original lab uses port 8080. The separate practice copy uses 8081.

Start with one question. When you click Send in Postman, how does a payment failure become a row in PostgreSQL? Follow the same incident through this guide. The code links open the actual files. Short examples isolate the lines worth studying.

**First reading** — Read sections 1–4 and follow one successful request. On your next pass, read sections 5–8 and predict the result of each error example. Section 9 is a hands-on lab. Stop at each checkpoint and explain it aloud.

## 1. What we built, in order

| Stage | What changed | Why it mattered |
|---|---|---|
| Foundation | Initialized the repository, organized folders, started PostgreSQL with Docker Compose | Gave the service a database that survives container restarts |
| First working API | Generated the Java service, connected PostgreSQL, created the entity, repository, service and controller | Created, listed, retrieved and deleted incidents in Postman |
| Step 1 | Reviewed CreateIncidentRequest and the validation dependency, refreshed VS Code’s Java workspace | Defined the four input fields and investigated red imports despite a successful build |
| Step 2 | Added IncidentResponse | Defined the eight fields clients receive |
| Step 3 | Mapped saved and retrieved entities to response records | Kept database objects inside the application |
| Step 4 | Changed POST to accept a request record and build a fresh entity | Kept ID, status and timestamps under server control |
| Step 5 | Activated validation with @Valid and added controller tests | Blank titles now return 400 before the service runs |
| Step 6A | Centralized validation errors | Clients can display a message beside each invalid field |
| Step 6B | Added IncidentNotFoundException | Missing records produce 404 for GET and DELETE |
| Step 6C | Handled invalid UUIDs, unknown severity and unreadable JSON | Clients receive useful 400 responses even when conversion fails |
| Step 7A | Added UpdateIncidentStatusRequest and compiled it | Prepared the input for a future status update |

**Working today** — One Java service, one PostgreSQL database and four incident endpoints. CRUD means create, read, update and delete. We have two ways to read. Update is still pending. The AI service, dashboard and cloud architecture in the project overview are future work.

## 2. The pieces on your computer

An **incident** records a problem affecting a service. For example, payments might fail while the rest of a shop still works. **Severity** describes the impact. **Status** describes the progress of the investigation. A critical incident can still be open.

```text
Postman on Windows           Java process on Windows          Docker container
HTTP request  ────────────▶  Spring Boot on port 8080  ────▶  PostgreSQL on port 5432
JSON response ◀────────────  Controller and service    ◀────  Rows in the incidents table
```

An **API** is an agreement about what a client can request and what it receives. HTTP supplies a method such as GET, a path such as /api/incidents, optional headers and an optional body. JSON is the text format we use for request and response data. A status code tells the client how the request ended.

### Database setup

Open [docker-compose.yml](../docker-compose.yml). The service named `postgres` uses the PostgreSQL 18 image. Docker runs it in a container called `sentinelops-postgres`. The port mapping `5432:5432` connects your computer’s port to the container’s port. The named volume `postgres_data` keeps database files between restarts. The health check runs `pg_isready` to check whether PostgreSQL accepts connections. It does not test the Java API.

Open [application.properties](../backend/incident-service/src/main/resources/application.properties). Spring reads this configuration when it starts.

| Setting | Meaning in this project |
|---|---|
| `spring.application.name` | Identifies the application as incident-service |
| `spring.datasource.url` | The JDBC connection points to the sentinelops database on localhost port 5432 |
| `spring.datasource.username` and password | Credentials used by Java to connect to PostgreSQL |
| `spring.jpa.hibernate.ddl-auto=update` | Hibernate attempts to align the database schema with the entity at startup. This explains how the incidents table appeared. Review schema migrations separately before production use. |
| `show-sql` and `format_sql` | Print formatted database statements in the terminal for learning |
| `open-in-view=false` | Spring does not keep a persistence context open throughout the web request. We prepare response data in the service. |

**Local configuration update** — Copy the root .env.example to .env for a new setup and supply a private POSTGRES_PASSWORD. Both Compose and the Java service read this setting. Keep .env out of Git.

### Build and startup

Open [pom.xml](../backend/incident-service/pom.xml). Maven reads this build file to find the libraries and Java version. A starter groups related libraries. This project uses Java 25, Spring Boot 4.2.0 and a Maven 3.10.2 wrapper. The wrapper lets you run the project’s Maven version with `mvnw.cmd`.

| Dependency | Job |
|---|---|
| Web MVC | Routes HTTP requests to Java methods and supports JSON conversion |
| Data JPA | Supplies repository support and Hibernate for database access |
| Validation | Checks constraints such as @NotBlank |
| PostgreSQL driver | Carries database operations over JDBC, Java’s database interface |
| Actuator | Supplies operational features such as health reporting |
| Test starters | Supply tools for running tests and checking results |

Open [IncidentServiceApplication.java](../backend/incident-service/src/main/java/com/sentinelops/incident/IncidentServiceApplication.java).

```java
@SpringBootApplication
public class IncidentServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(IncidentServiceApplication.class, args);
    }
}
```

Java starts at `main`. The word `static` allows Java to call it without creating an instance. `void` means the method returns no value. `args` contains command-line arguments. The class reference tells Spring Boot where to start.

An **annotation** is metadata written with @. Spring reads `@SpringBootApplication` to configure the application, discover components in this package and its subpackages, and enable automatic configuration using the libraries and settings it finds. In this web application, startup also starts an embedded web server. A running server can receive requests. A successful compile alone only produces compiled classes.

**Checkpoint** — Which program listens on 8080? Spring Boot’s web server. Which one stores rows? PostgreSQL on 5432.

## 3. How Java represents an incident

Open [Incident.java](../backend/incident-service/src/main/java/com/sentinelops/incident/entity/Incident.java). A Java class describes the fields and behavior of an object. Each `new Incident()` creates one object in memory. An **entity** is a Java object whose data can be stored in a database. Saving a new incident normally creates one row.

JPA, or Jakarta Persistence, defines the rules for mapping objects to database tables. Hibernate implements those rules and generates SQL. SQL is the language used to read and change the database.

```java
@Entity
@Table(name = "incidents")
public class Incident {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Other fields and methods omitted here.
}
```

`@Entity` marks the class for persistence. `@Table` names the table. `@Id` identifies the primary key, which uniquely identifies a row. `@GeneratedValue` asks the persistence provider to generate a UUID, a unique identifier such as `550e8400-e29b-41d4-a716-446655440000`.

| Java field | Who supplies it? | How it works |
|---|---|---|
| id | Persistence provider | Generated when the entity is persisted |
| title | Client | Required text, up to 200 characters |
| description | Client | Optional, up to 5,000 characters in the request. The database column uses TEXT. |
| serviceName | Client | Required service name such as payments |
| severity | Client | LOW, MEDIUM, HIGH or CRITICAL |
| status | Entity | Starts at OPEN. Other values are INVESTIGATING, RESOLVED and CLOSED. |
| createdAt | Entity callback | Set before insertion and excluded from normal updates |
| updatedAt | Entity callback | Set on insertion and refreshed before an entity update |

An `enum` defines a fixed set of named values. `Incident.Severity` means the Severity enum declared inside Incident. `@Enumerated(EnumType.STRING)` stores the name, such as HIGH, in the database. `@Column(nullable = false)` disallows database nulls. An empty string is still a string. That distinction explains why we also need input validation.

The public no-argument constructor lets JPA and our service create an incident. A `private` field is accessed through the class’s methods. A getter such as `getTitle()` reads the value. A setter such as `setTitle(String title)` assigns it. In `this.title = title`, the left side is the object’s field and the right side is the incoming argument.

```java
@PrePersist
protected void onCreate() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
}
```

Hibernate invokes this callback before inserting the row. Reading the clock once gives both timestamps the same initial value. `@PreUpdate` refreshes updatedAt before an entity update. `Instant` represents a moment in time. A JSON timestamp ending in Z uses UTC. For example, 08:00 UTC is 13:30 in India.

**Relationships** — Today `serviceName` is plain text. Several incidents can contain the same name. There is no separate service table or foreign key. If we later introduce a service entity, many incidents could refer to one service by ID. That would be a many-to-one relationship.

## 4. Repository, service and controller

These three pieces were built before the DTO refactor. The examples below show their current form so you can follow along in VS Code.

### Repository — working with rows

Open [IncidentRepository.java](../backend/incident-service/src/main/java/com/sentinelops/incident/repository/IncidentRepository.java).

```java
public interface IncidentRepository
        extends JpaRepository<Incident, UUID> {
}
```

An interface describes operations an implementation must provide. `extends` inherits operations from JpaRepository. The types inside angle brackets describe what the repository stores and what identifies it. Spring Data creates the implementation at runtime. That is why this short file can already do useful work.

| Call | Question it answers |
|---|---|
| `save(incident)` | What entity was saved? |
| `findAll()` | Which incidents exist? An empty result gives an empty list. |
| `findById(id)` | Is there a matching incident? Returns an Optional that can contain one result or be empty. |
| `existsById(id)` | Does this ID exist? Returns true or false. |
| `deleteById(id)` | Remove the row with this ID. |

### Service — deciding what should happen

Open [IncidentService.java](../backend/incident-service/src/main/java/com/sentinelops/incident/service/IncidentService.java). `@Service` marks a class for Spring to create and manage. A Spring-managed object is called a **bean**.

```java
private final IncidentRepository incidentRepository;

public IncidentService(IncidentRepository incidentRepository) {
    this.incidentRepository = incidentRepository;
}
```

The service needs a repository to do its work. This makes the repository a **dependency**. Spring constructs the service and passes in the repository. This is **constructor injection**. The constructor has the same name as the class and no return type. `final` keeps the reference fixed after assignment. The repository can still change rows.

The controller receives its service the same way. With a single constructor Spring can use it without an explicit @Autowired. In a test we can supply a fake repository ourselves. The service code stays the same.

### Controller — matching a request to a method

Open [IncidentController.java](../backend/incident-service/src/main/java/com/sentinelops/incident/controller/IncidentController.java). `@RestController` tells Spring to use returned data as the HTTP response body. `@RequestMapping("/api/incidents")` gives these methods a shared path.

| Method and path | Handler | Successful result |
|---|---|---|
| POST /api/incidents | createIncident | 201 Created with an incident object |
| GET /api/incidents | getAllIncidents | 200 OK with a JSON array |
| GET /api/incidents/{id} | getIncidentById | 200 OK with a single object |
| DELETE /api/incidents/{id} | deleteIncident | 204 No Content with an empty body |

`@GetMapping("/{id}")` matches the final path segment. `@PathVariable UUID id` asks Spring to convert that text to a UUID. `ResponseEntity<IncidentResponse>` lets the controller choose the HTTP status and return a typed body. `ResponseEntity<Void>` means no response body is expected. A blank response after a successful DELETE is intentional.

**Checkpoint** — Who speaks HTTP? The controller. Who decides how to create an incident? The service. Who requests database operations? The repository.

## 5. Steps 1–4 • Follow a payment incident through the code

A **DTO**, or Data Transfer Object, defines the data crossing a boundary. Our first version exchanged entities directly. We then separated client input, stored data and output. Follow this sample POST request.

```json
{
  "title": "Payment failure",
  "description": "Checkout returns HTTP 500",
  "serviceName": "payments",
  "severity": "HIGH"
}
```

### Step 1 • Define the input

[CreateIncidentRequest.java](../backend/incident-service/src/main/java/com/sentinelops/incident/dto/CreateIncidentRequest.java) is a Java record with four components. A record supplies a constructor, accessors, equality, a hash code and a text representation. Its component references are final. Read the title with `request.title()`. Records use the component name as the accessor.

Spring MVC reads the JSON using a message converter. Jackson converts the JSON text into Java values. This is **deserialization**. The string HIGH becomes `Incident.Severity.HIGH`. The request record contains no ID, status or timestamps.

### Step 2 • Define the output

[IncidentResponse.java](../backend/incident-service/src/main/java/com/sentinelops/incident/dto/IncidentResponse.java) contains all eight fields from section 3. The client can see generated information such as the incident ID. If we later add a private database field, this record still exposes only its declared fields.

### Step 3 • Map an entity to a response

Find `toResponse` in [IncidentService.java](../backend/incident-service/src/main/java/com/sentinelops/incident/service/IncidentService.java). This helper reads the eight getters and passes the values into the IncidentResponse constructor in the record’s declared order. Its `private static` modifiers mean it is internal to the class and needs no service instance. Watch the order of title, description and serviceName. Java accepts all three as strings even if you accidentally swap them. The mapping tests catch this.

The list endpoint applies the helper to every row.

```java
return incidentRepository.findAll().stream()
        .map(IncidentService::toResponse)
        .toList();
```

`stream()` starts processing the list. `map` converts each item. The method reference `IncidentService::toResponse` means the same thing here as `incident -> toResponse(incident)`. The arrow introduces a short function called a lambda. `toList()` gathers the results. Two rows give two response records. Zero rows give `[]`.

The single-record endpoint works with an Optional instead of a list.

```java
return incidentRepository.findById(id)
        .map(IncidentService::toResponse)
        .orElseThrow(() -> new IncidentNotFoundException(id));
```

Here `map` converts the value only if present. When empty, `orElseThrow` calls the zero-argument lambda to create the exception. The exception ends the normal return path.

### Step 4 • Build and save a new incident

Read this method from top to bottom.

```java
public IncidentResponse createIncident(CreateIncidentRequest request) {
    Incident incident = new Incident();
    incident.setTitle(request.title());
    incident.setDescription(request.description());
    incident.setServiceName(request.serviceName());
    incident.setSeverity(request.severity());

    return toResponse(incidentRepository.save(incident));
}
```

1. `public` allows the controller to call the method. The return type is IncidentResponse. The input is a CreateIncidentRequest named request.
2. `new Incident()` creates an object. Its field initializer sets status to OPEN.
3. In `incident.setTitle(request.title())` the inner call reads “Payment failure” and the outer call writes it to the new entity. Three more calls copy the remaining input.
4. `save` persists the entity. The persistence provider supplies the ID and the callback fills the timestamps. Only the four copied client fields influence this mapping. Extra JSON properties cannot set the initial status through it.
5. `toResponse` reads the saved result. The controller returns `ResponseEntity.status(HttpStatus.CREATED).body(createdIncident)`. Jackson writes the record as JSON. This reverse conversion is **serialization**.

An illustrative response follows. Your UUID and times will differ.

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "title": "Payment failure",
  "description": "Checkout returns HTTP 500",
  "serviceName": "payments",
  "severity": "HIGH",
  "status": "OPEN",
  "createdAt": "2026-12-14T08:00:00Z",
  "updatedAt": "2026-12-14T08:00:00Z"
}
```

**Try explaining this** — Why call save before toResponse? The response should include the generated ID and timestamps. Mapping the new object too early could return nulls.

## 6. Step 5 • Validate a request before saving

In the POST method, look for `@Valid @RequestBody CreateIncidentRequest request`. `@RequestBody` tells Spring where the data comes from. After conversion, `@Valid` asks the validator to check the record. The controller method runs only if these checks succeed.

| Field | Rule | Example |
|---|---|---|
| title | @NotBlank and @Size(max = 200) | Whitespace fails. Exactly 200 characters passes. |
| description | @Size(max = 5000) | Omitted or null is allowed. 5,001 characters fails. |
| serviceName | @NotBlank | Missing, empty and whitespace-only values fail. |
| severity | @NotNull | Missing or null fails validation. SUPER_HIGH fails earlier during conversion. |

**What happened in our first Postman test?** The blank title initially produced 201. The running Java process had started before the validation code was compiled. Restarting it loaded the updated classes and the same request returned 400. A restart does not remove a previously saved row.

## 7. Steps 6A–6C • Know where an error came from

Open [GlobalExceptionHandler.java](../backend/incident-service/src/main/java/com/sentinelops/incident/exception/GlobalExceptionHandler.java). `@RestControllerAdvice` lets Spring look here for handlers across controllers. Each `@ExceptionHandler` names an exception type. Spring selects the matching method and uses its response.

### 6A • The request was readable but failed a rule

`MethodArgumentNotValidException` contains the validation results. `getBindingResult().getFieldErrors()` supplies the individual problems. The loop uses `var` so Java infers the type of each error. A `Map<String, String>` associates field names with messages. `putIfAbsent` keeps the first message per field. LinkedHashMap preserves insertion order, though the order of reported violations can vary.

For an empty title with the other fields valid, the response looks like this.

```json
{
  "timestamp": "2026-12-14T08:01:00Z",
  "status": 400,
  "error": "Validation Failed",
  "message": "Invalid request data",
  "path": "/api/incidents",
  "fieldErrors": { "title": "Title is required" }
}
```

The nested ApiErrorResponse record defines these six fields. The numeric status mirrors the HTTP response. The path comes from the incoming request. A frontend can display `fieldErrors.title` beside the title input.

### 6B • The ID was valid but the incident was missing

[IncidentNotFoundException.java](../backend/incident-service/src/main/java/com/sentinelops/incident/exception/IncidentNotFoundException.java) extends RuntimeException. That makes it an unchecked exception. `super("Incident not found: " + id)` passes a message to the parent constructor. The service can signal a missing incident without knowing how HTTP works.

GET by ID uses `orElseThrow`. DELETE first checks `existsById`. The `!` operator means “false” in this condition. When no record exists, the service throws the same exception and skips deletion. The advice converts it into 404 with the incident ID in the message and an empty fieldErrors object.

### 6C • Spring could not convert the input

| Example | What failed | What the caller sees |
|---|---|---|
| GET /api/incidents/abc | MethodArgumentTypeMismatchException during conversion to UUID | 400 with an ID format message |
| POST with severity SUPER_HIGH | HttpMessageNotReadableException with a Jackson InvalidFormatException for Severity | 400 with the four allowed severity values |
| POST with a missing comma | HttpMessageNotReadableException while reading JSON | 400 with “Malformed or unreadable JSON request body” |

The handler checks the cause and target type before giving severity-specific advice. `Incident.Severity.values()` supplies the list of allowed options. The shared `badRequest` helper builds a 400 response. `Map.of()` creates an empty map when no individual field can be identified.

**Remember your 405** — POST to an individual incident path returned Method Not Allowed. Switching to GET with the same valid but absent UUID produced the custom 404. Method selection happens before the service can look up a row. The current advice has no custom 405 handler.

**Quick check** — What happens if you send `"severity": null` versus `"severity": "SUPER_HIGH"`? Both return 400. Null reaches @NotNull. The unknown name fails while Jackson is creating the Java value.

## 8. Step 7A • The exact stopping point

Open [UpdateIncidentStatusRequest.java](../backend/incident-service/src/main/java/com/sentinelops/incident/dto/UpdateIncidentStatusRequest.java).

```java
public record UpdateIncidentStatusRequest(
    @NotNull(message = "Status is required")
    Incident.Status status
) {}
```

This defines one input value for a future partial update. A proposed request body is `{"status":"INVESTIGATING"}`. The enum defines the available names. A separate business rule must decide which change is allowed from the current state. For example, should OPEN be allowed to jump directly to CLOSED? That decision is still pending.

**There is no PATCH route yet.** The record compiled. Its constraint will be exercised when a controller accepts and validates it. Step 7B is the planned service logic. Transaction management, transition checks and endpoint tests remain future work.

## 9. Hands-on lab in Windows CMD and Postman

Use a **Command Prompt** terminal in VS Code. Open Docker Desktop first. If the application is already running and you want to reload changed code, stop that instance with Ctrl+C before starting another.

```cmd
cd /d "C:\Users\Satish Yadav\SentinelOps"
docker compose up -d postgres
docker compose ps
cd backend\incident-service
java -version
mvnw.cmd -version
mvnw.cmd clean spring-boot:run
```

Wait for PostgreSQL to be healthy and for the Java terminal to report `Started IncidentServiceApplication`. Leave the terminal running. The clean phase clears Maven’s generated build output. Your PostgreSQL volume is separate.

### First exercise • Follow one incident

1. In Postman select POST and enter `http://localhost:8080/api/incidents`. Choose Body → raw → JSON. Paste the first JSON example from section 5. Send once. Expect 201. Copy the returned ID. Each successful POST creates a new row.
2. Switch to GET and Body → none. Send to the same URL. Expect 200 and an array. Find your ID.
3. Add a slash and your copied ID to the URL. Send GET. Expect 200 and one object. Check that its status is OPEN.
4. Optional cleanup only for the temporary record you just created. Double-check its ID and title, then use DELETE on that exact URL. Expect 204 with no body. Skip this step if you want to keep the row.
5. If you deleted the test row, send GET to its URL again. Expect 404 and the custom message.

### Second exercise • Change one thing at a time

Start each POST from the valid example in section 5. Use the collection URL for POST. For GET use Body → none.

| Change | Expected result |
|---|---|
| Replace the title with an empty string | 400 and fieldErrors.title |
| Set title and serviceName to empty strings and severity to null | 400 and messages for all three fields |
| Set severity to SUPER_HIGH | 400 and the allowed values |
| Remove the comma after the title | 400 and the unreadable JSON message |
| GET `http://localhost:8080/api/incidents/abc` | 400 for the invalid UUID |
| GET `http://localhost:8080/api/incidents/00000000-0000-0000-0000-000000000000` | 404 if that valid ID is absent |

### See the database side

From a second CMD terminal at the repository root, this read-only query displays recent rows. Compare your POST response ID with a row before deleting your test incident.

```cmd
cd /d "C:\Users\Satish Yadav\SentinelOps"
docker compose exec postgres psql -U sentinel_user -d sentinelops -c "SELECT id, title, severity, status FROM incidents ORDER BY created_at DESC LIMIT 5;"
```

### Run the automated checks

```cmd
cd /d "C:\Users\Satish Yadav\SentinelOps\backend\incident-service"
mvnw.cmd -Dtest=IncidentControllerTest,IncidentServiceTest test
```

| Test file | What it teaches |
|---|---|
| [IncidentServiceTest.java](../backend/incident-service/src/test/java/com/sentinelops/incident/service/IncidentServiceTest.java) | Two tests use Mockito to simulate repository calls and verify field mapping. ArgumentCaptor lets the test inspect the entity passed to save. |
| [IncidentControllerTest.java](../backend/incident-service/src/test/java/com/sentinelops/incident/controller/IncidentControllerTest.java) | Thirteen test cases use MockMvc to simulate HTTP requests, including parameterized cases that repeat a test with different inputs. The missing-record cases use the real service with a mocked repository. |
| [IncidentServiceApplicationTests.java](../backend/incident-service/src/test/java/com/sentinelops/incident/IncidentServiceApplicationTests.java) | A separate @SpringBootTest checks whether the application context starts. It can require the configured database. The targeted command above excludes it. |

Read tests in three parts. **Arrange** prepares inputs and simulated dependencies. **Act** calls the method or sends a simulated request. **Assert** compares actual results with expectations. For example, `andExpect(status().isBadRequest())` checks HTTP 400. `verifyNoInteractions(service)` checks that invalid input never reached the service.

On 14 December 2026, all 15 targeted cases passed again with the Step 7A DTO present. Earlier Postman checks separately confirmed validation, the missing-record GET and the three conversion errors. The new DTO compiled, but PATCH is still pending.

### Troubleshooting from this project

| Symptom | First check |
|---|---|
| Red validation imports while Maven compiles | Verify the validation starter is present. In VS Code use Ctrl+Shift+P → Java: Clean Java Language Server Workspace and let it reimport. Avoid adding a second copy of the dependency. |
| Connection refused on 8080 | Check the Java startup log and the requested port. |
| PostgreSQL connection failure | Run `docker compose ps` at the repository root. Compare host, port, database and credentials privately. |
| Old behavior after changing code | Restart the running Java process. Compiling in another terminal does not replace the loaded classes. |
| 405 Method Not Allowed | Compare the method and URL as a pair using section 4. |
| 400 instead of 404 | Check whether the last path segment is a syntactically valid UUID. |

**Final exercise** — Without looking at the code, describe what happens to the title “Payment failure”. Start with JSON, name the request record and setter, identify who saves the entity, and explain why the returned object has an ID. Then repeat with a blank title and say where execution stops. If you can explain both paths, you understand the foundation for Step 7B.
