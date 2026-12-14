# SentinelOps from an empty folder

**Windows 11 • Spring Boot for beginners • 14 December 2026 • through Step 7A**

You are building a small incident tracker. An engineer can report “Checkout is failing”, look it up later, list reports and remove a test report. You will see where the data lives, how Java retrieves it and why incorrect inputs get different answers.

## Choose a starting point

- **Learning on your existing project?** Leave its files alone. Start with [the illustrated request walkthrough](incident-service-guide.md). Return here to understand setup.
- **Rebuilding for practice?** Follow lessons 1–8 in a new folder. Keep this handbook open in a second window. Use [the complete file listings](step-7a-source.md) as your answer key. Each listing includes the package and imports.
- **Using the companion ZIP?** Extract it into an empty folder named `SentinelOpsPractice` in your Windows home directory. Open the folder containing `docker-compose.yml`. Complete lesson 1, skip file creation, then follow the password and startup instructions in lessons 3 and 7. The ZIP contains the working source, so you can also compare it against your own version.

**How the books fit together** — This handbook explains how to rebuild. The [development journal](incident-service-guide.md) follows the original feature sequence and explains the Java line by line. The [file listings](step-7a-source.md) give the final code in dependency order. In VS Code use Ctrl+Shift+V to preview a Markdown file, then click a heading in the Outline panel to move between lessons.

### What we can verify about the beginning

The local Git history starts with `27c0329` (README), followed by `38543f8` (architecture, Compose, ignore rules and README). The Java files were present in the working folder but untracked when this handbook was written. A clone of those commits alone cannot recreate the Java service. The later sequence comes from the handover, source, tests and your Postman results. The exact installer clicks, generator selections and intermediate source versions were not recorded. The procedure below reconstructs the working result and labels practice-specific changes.

**The original sequence** — Repository → Docker database → generated Spring application → entity → repository → service → controller → four initial endpoints → input and output DTOs → mapping → validation → exception handling → status request record. During the rebuild we create referenced classes first so you can compile without temporary missing-class errors.

## 1. Prepare a Windows workstation

Use **Command Prompt (CMD)** for the command blocks. In VS Code choose Terminal → New Terminal, then select Command Prompt from the terminal profile menu. If a tool is already installed and passes its check, skip its installer.

| Tool | Installation and purpose | Check in a new terminal |
|---|---|---|
| Git | Install [Git for Windows](https://git-scm.com/install/windows). Git saves versions locally. | `git --version` |
| Java | Choose a Windows JDK 25 matching your CPU from [Temurin](https://adoptium.net/temurin/releases/?version=25). Run the [MSI installer](https://adoptium.net/installation/windows/), include PATH and JAVA_HOME options. The JDK contains the compiler. | `java -version` and `javac -version` should both show 25 |
| Editor | Install [VS Code](https://code.visualstudio.com/download). In Extensions search for Extension Pack for Java by Microsoft and install it. See [Java setup](https://code.visualstudio.com/docs/java/java-tutorial). | `code --version` |
| Database runtime | Check [Docker Desktop for Windows requirements](https://docs.docker.com/desktop/setup/install/windows-install/). Use the Windows installer and WSL 2 backend with Linux containers. Start Docker Desktop and wait for its engine. | `docker version` should show Client and Server. Then run `docker compose version`. |
| HTTP client | Install the [Postman desktop app](https://www.postman.com/downloads/). Create a workspace and collection named SentinelOps Practice. | Open a new HTTP request and locate the method menu, URL, Body and Send button. |

If WSL is missing, follow [Microsoft’s WSL setup](https://learn.microsoft.com/en-us/windows/wsl/install). Run `wsl --install` in an administrator terminal if required, restart Windows when prompted, finish the Linux setup, then check `wsl --status`. If Java versions disagree, compare `where java`, `where javac` and `echo %JAVA_HOME%`. JAVA_HOME should point to the JDK directory above bin. Reopen VS Code after environment changes.

**Why only these tools?** The Maven wrapper downloads Maven on the first build. Docker runs PostgreSQL. You do not need a separate PostgreSQL server, Python, Node.js, Kafka or a cloud account for these lessons. The first downloads require internet access.

**Checkpoint** — Java runs your code, Maven builds it, Docker runs the database, Postman sends HTTP requests, Git saves snapshots. Try explaining which one you would check if Java builds but the database is offline.

## 2. Create a project and record the first version

Use a fresh folder to protect your existing SentinelOps work. If this practice folder already contains files, stop and choose another empty folder. Use that path consistently.

```cmd
cd /d "%USERPROFILE%"
mkdir SentinelOpsPractice
cd SentinelOpsPractice
git init -b main
mkdir backend\ai-service frontend infrastructure docs scripts
echo # SentinelOps Practice>README.md
code .
```

`cd /d` changes drive and directory. Quoting the path handles spaces in a user name. `code .` opens the current folder. In VS Code Explorer, create `.gitignore` at the root using listing 01. Verify the name has no .txt suffix. Create `docs/architecture.md` with two sentences describing today’s Java API and PostgreSQL database. For the longer vision see [the original architecture notes](architecture.md).

```cmd
git status
git add README.md .gitignore docs/architecture.md
git diff --cached
git commit -m "Initialize SentinelOps practice project"
git log --oneline
```

Git tracks files. Empty directories may disappear from a fresh clone until you add files. `git add` stages selected changes. `git diff --cached` shows what the next commit will contain. `git commit` records that snapshot locally. If Git asks for your identity, set it in this practice repository using your own details and repeat the commit.

```cmd
git config user.name "Your Name"
git config user.email "your-address@example.com"
```

**Exercise** — Edit one sentence in the README, save it and run `git diff`. Explain why the edit is visible before you make another commit.

## 3. Start an isolated database

Create `docker-compose.yml` at the project root from listing 02. The practice version uses host port **5433** and a separate Compose project with its own volume. The original service uses 5432. The practice web server will use **8081** while the original uses 8080. This lets the two projects coexist.

Create a file named `.env` beside docker-compose.yml. Use a unique random practice password, for example 32 random letters and digits generated by a password manager. Replace the placeholder and save the file locally.

```dotenv
POSTGRES_PASSWORD=REPLACE_WITH_YOUR_OWN_RANDOM_VALUE
```

```cmd
git check-ignore .env
docker compose config --quiet
docker compose up -d postgres
docker compose ps
docker compose exec postgres psql -U sentinel_user -d sentinelops -c "SELECT current_database(), current_user;"
```

The first command should print `.env`. If it does not, fix the ignore file before staging anything. The quiet configuration check avoids displaying resolved credentials. Wait for healthy status before running the query. Expect `sentinelops` and `sentinel_user`. If startup fails, inspect `docker compose logs --tail 40 postgres` locally.

**Read the configuration** — The image supplies PostgreSQL 18. The container listens internally on 5432. Your Java process connects to 5433 on the host. The volume preserves rows when the container stops. The health check asks if PostgreSQL accepts connections. The password is used when the database is initialized. Changing .env later does not reset an existing user’s password.

Docker Compose reads .env for the database. A Java process started from CMD needs that setting too. With the single-line .env above, run this from the practice root in the **same CMD window** you will use for Maven.

```cmd
for /f "tokens=1,* delims==" %A in (.env) do @if "%A"=="POSTGRES_PASSWORD" set "POSTGRES_PASSWORD=%B"
if defined POSTGRES_PASSWORD echo Practice password loaded
```

This uses single percent signs in interactive CMD. Repeat after opening a fresh terminal. The application properties in listing 05 read the environment variable. The practice copy contains no password value. Keep the existing project’s original configuration private.

## 4. Generate and understand the Spring project

Open [Spring Initializr](https://start.spring.io/). It generates a starter directory, dependencies, a main application class, a smoke test and build scripts. Choose these settings to reconstruct the project.

| Setting | Selection |
|---|---|
| Project / language | Maven / Java |
| Spring Boot | 4.2.0 if offered. The supplied pom.xml pins the recorded version. |
| Group | com.sentinelops |
| Artifact and name | incident-service |
| Package name | com.sentinelops.incident |
| Packaging / Java | Jar / 25 |
| Dependencies | Spring Web, Spring Data JPA, PostgreSQL Driver, Validation, Spring Boot Actuator |

Click Generate and extract the download. Place the generated service under `backend/incident-service`. Check that `backend/incident-service/pom.xml` exists directly at that path. Avoid an extra nested incident-service folder. If the generator offers different versions or dependency names, use the companion ZIP’s wrapper files and listings 03–05 for the recorded build. The ZIP includes `mvnw`, `mvnw.cmd` and `.mvn/wrapper/maven-wrapper.properties`. Copy the hidden .mvn directory too.

**Compare before continuing** — Use the complete POM and wrapper settings from listings 03 and 04 in the practice copy. Replace generated application.properties with listing 05. Keep the package and class names from listing 06. Remove any duplicate generated entry point from the practice copy if its generated name differs. The generated smoke test should match listing 17.

```cmd
cd backend\incident-service
mvnw.cmd -version
mvnw.cmd compile
```

Expect Maven 3.10.2 and Java 25. An initial build can take time while Maven downloads libraries. The parent in the POM supplies shared version choices. Each dependency adds a capability. The PostgreSQL driver has runtime scope because the application needs it when connecting. Test-scoped libraries support the test code. The Spring Boot plugin runs and packages the app. The timezone option applies to the plugin’s launch. An Instant still represents a moment in UTC.

**Exercise** — Open the main class. Find `main` and `SpringApplication.run`. Read [the startup explanation](incident-service-guide.md#2-the-pieces-on-your-computer). Predict whether `mvnw.cmd compile` starts a server. It only checks and builds the Java code.

## 5. Create the Java files in a buildable order

From the service directory, the production package starts at `src/main/java/com/sentinelops/incident`. The test package starts at `src/test/java/com/sentinelops/incident`. In VS Code Explorer create a new file using each relative path in the [source listings](step-7a-source.md). The first line of each Java file declares its package. The public class or record name matches the filename. An import lets you use a short class name in place of its full package name.

| Order | Create or check | Read before continuing |
|---|---|---|
| 06 | IncidentServiceApplication | Why does the main class sit above controller and service packages? Spring searches underneath its base package. |
| 07 | entity/Incident | Identify the primary key, two enums and two callbacks. Draw a row with eight columns. |
| 08 | repository/IncidentRepository | Read JpaRepository’s two type arguments aloud. Which one identifies the row? |
| 09–10 | dto/CreateIncidentRequest, dto/IncidentResponse | Highlight the four input fields. Circle the four extra fields in the response. |
| 11 | exception/IncidentNotFoundException | Trace the UUID into the message passed to the parent constructor. |
| 12 | service/IncidentService | Trace createIncident, toResponse, getAllIncidents, getIncidentById and deleteIncident. |
| 13 | controller/IncidentController | Pair each mapping annotation with its HTTP method and path. |
| 14 | exception/GlobalExceptionHandler | Locate the exception type above each method. Predict the response for an invalid ID and for a valid but absent ID. |
| 15 | dto/UpdateIncidentStatusRequest | Identify the one field. No controller uses this record yet. |
| 16–18 | Controller, application and service tests | Place these under src/test/java. Production code belongs under src/main/java. |

Save each group with Ctrl+S. Run `mvnw.cmd compile` after 08, 12 and 15. Run `mvnw.cmd test-compile` after 18. This separates Java errors from database or HTTP errors. The [walkthrough](incident-service-guide.md) explains each method and annotation. You do not need to memorize the files.

## 6. Follow a request with the debugger

The controller receives a CreateIncidentRequest. Its constructor already received the service from Spring. Similarly, the service constructor received a repository. When you see `new Incident()`, the service is creating fresh data for this request. That object and the shared service bean have different lifetimes.

**Exercise using VS Code** — With no other practice server running, open VS Code from a terminal that has the password variable available, or configure it privately for your debug session. Make sure the debugger uses the practice properties. Open IncidentServiceApplication.java and choose Debug above main. Click the gutter beside `Incident incident = new Incident();` to set a breakpoint. Send the valid POST from lesson 7. In Variables, expand request. Press F10 to step over each setter. Observe OPEN before save. Resume with F5. The response now has a UUID and timestamps. Stop debugging before using the Maven launch command.

**Why this exercise works** — The input arrives as JSON text, then becomes a Java record. The service copies values into an entity. Persistence creates a row. The service maps the saved result into an output record. The controller selects 201. JSON conversion writes the response. Send a blank title and the breakpoint should never be reached because validation happens earlier.

## 7. Run and verify the practice project

From a fresh CMD terminal, use the following sequence. The database may already be running. If you extracted the ZIP, first create the local .env described in lesson 3. Confirm the database is healthy.

```cmd
cd /d "%USERPROFILE%\SentinelOpsPractice"
docker compose up -d postgres
docker compose ps
for /f "tokens=1,* delims==" %A in (.env) do @if "%A"=="POSTGRES_PASSWORD" set "POSTGRES_PASSWORD=%B"
cd backend\incident-service
mvnw.cmd -Dtest=IncidentControllerTest,IncidentServiceTest test
mvnw.cmd spring-boot:run
```

Expect 15 targeted tests, then a startup message for IncidentServiceApplication. These tests simulate dependencies. To include the separate application context test, use `mvnw.cmd test` with the practice database available and password loaded. Keep the running server terminal open for Postman.

In Postman set **POST** to `http://localhost:8081/api/incidents`. Choose Body → raw → JSON and send once.

```json
{
  "title": "Checkout is failing",
  "description": "Payments return HTTP 500",
  "serviceName": "payments",
  "severity": "HIGH"
}
```

Expect 201 with OPEN, an ID and two timestamps. Copy the ID from this response. In a second CMD window, inspect the database from the practice root.

```cmd
cd /d "%USERPROFILE%\SentinelOpsPractice"
docker compose exec postgres psql -U sentinel_user -d sentinelops -c "SELECT id, title, status FROM incidents ORDER BY created_at DESC LIMIT 5;"
```

Find the same ID. The POST response and SQL query are two views of the same saved incident. Repeat the following checks using the base URL `http://localhost:8081/api/incidents`. Start each POST from the original valid body.

| Action | Expected evidence |
|---|---|
| GET the base URL with Body → none | 200 and a JSON array containing your ID |
| GET the base URL followed by a slash and your ID | 200 and one incident |
| POST with title set to an empty string | 400 with fieldErrors.title |
| POST with both title and serviceName blank, severity null | 400 with three field messages |
| POST with severity SUPER_HIGH | 400 listing the four allowed values |
| POST with the first comma removed | 400 for unreadable JSON |
| GET the base URL followed by /abc | 400 for UUID format |
| Optional DELETE using only your new practice ID | 204 with an empty body |
| GET that ID after deleting your practice record | 404 with a message containing the ID |

For the original application, use the original [lab on port 8080](incident-service-guide.md#9-hands-on-lab-in-windows-cmd-and-postman). If you get 405, check the method selector. If a build succeeds but behavior looks old, check the running port and restart the correct process. For a password failure, check the terminal variable and the credentials used to initialize the practice volume.

Stop the Java application with Ctrl+C. From the practice root run `docker compose stop postgres` to stop the database and retain its data. Run `docker compose up -d postgres` next time. Avoid removing volumes if you want to retain rows.

## 8. Save your work and review it

Use these commands in the **practice copy only**. The ZIP contains no .git folder. If you started with the ZIP, run `git init -b main` there once before staging. The source ignores .env, generated build output and IDE files.

```cmd
cd /d "%USERPROFILE%\SentinelOpsPractice"
git check-ignore .env
git status --short
git add .gitignore README.md docker-compose.yml docs backend/incident-service
git diff --cached --stat
git diff --cached
```

Review the staged files. Press q to exit Git’s pager. Confirm that no passwords, .env, target output or local credentials appear. The practice properties should contain the variable reference `${POSTGRES_PASSWORD}`. If something private was staged after your first commit, use `git restore --staged -- path-to-file` and fix it before committing.

```cmd
git commit -m "Build incident API through status request DTO"
git log --oneline
git status
```

**Optional GitHub backup** — If you want to publish your practice work, create an empty private repository under your own account without initializing another README. Review [GitHub’s local project instructions](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github). Check `git remote -v`. For a new practice repository without a remote, substitute your actual account and repository name before running these commands. The push sends committed files to GitHub. Skip it when practising locally.

```cmd
git remote add origin https://github.com/YOUR_ACCOUNT/SentinelOpsPractice.git
git remote -v
git push -u origin main
```

## 9. Can you explain the code?

Try answering before reading the right column.

| Question | Check your answer |
|---|---|
| Why can a blank string get past a non-null column? | It is a value. @NotBlank also checks for empty and whitespace-only strings. |
| Which code decides that a newly created incident is OPEN? | The status field initializer in Incident. The create service never copies a client status. |
| Why does findById return Optional? | A valid ID may have no matching row. The service chooses how to handle that absence. |
| When can a 400 happen before @Valid? | A malformed JSON body or unrecognized enum value can fail conversion. |
| Why can 15 tests pass if PostgreSQL is offline? | The targeted controller and service tests substitute dependencies. They do not establish real database connectivity. |
| Why can’t I send PATCH yet? | Only the input record exists. The update method, route, transition policy and tests are still future work. |

**Finish line** — Draw the path of a successful POST without looking at the guide. Then point to where a blank title, an unknown severity and a missing incident stop. That is the foundation needed for Step 7B.
