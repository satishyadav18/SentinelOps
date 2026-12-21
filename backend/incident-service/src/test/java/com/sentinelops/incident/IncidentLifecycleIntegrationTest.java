package com.sentinelops.incident;

import com.sentinelops.incident.dto.IncidentPageResponse;
import com.sentinelops.incident.dto.IncidentResponse;
import com.sentinelops.incident.entity.Incident;
import com.sentinelops.incident.entity.Incident.Severity;
import com.sentinelops.incident.entity.Incident.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
class IncidentLifecycleIntegrationTest {
    private static final String ADMIN = UUID.randomUUID().toString();
    private static final String VIEWER = UUID.randomUUID().toString();

    @org.springframework.test.context.DynamicPropertySource
    static void credentials(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("ADMIN_TOKEN", () -> ADMIN);
        registry.add("VIEWER_TOKEN", () -> VIEWER);
    }
    @Autowired
    private JdbcTemplate database;

    private final String title = "Lifecycle test " + UUID.randomUUID();
    private RestClient api;
    private UUID id;

    @BeforeEach
    void createIncident(@LocalServerPort int port) {
        api = RestClient.builder().baseUrl("http://127.0.0.1:" + port + "/api/incidents")
                .defaultHeader("Authorization", "Bearer " + ADMIN).build();
        var response = api.post().body(Map.of(
                "title", title, "serviceName", "lifecycle-test", "severity", "HIGH"))
                .retrieve().toEntity(IncidentResponse.class);
        assertEquals(CREATED, response.getStatusCode());
        id = response.getBody().id();
        assertEquals(Status.OPEN, stored().status());
    }

    @AfterEach
    void removeTestIncident() {
        // HTTP requests commit independently, even if a later assertion fails.
        database.update("delete from incidents where title in (?, ?) and service_name = 'lifecycle-test'",
                title, title + " 50%_Timeout");
    }

    @Test
    void titleSearchMatchesPartialTextIgnoringCaseAndOuterSpaces() {
        String fragment = "  CYCLE TEST " + title.substring("Lifecycle test ".length(), title.length() - 4) + "  ";
        var result = api.get().uri("?title={term}", fragment).retrieve().body(IncidentPageResponse.class);
        assertEquals(1, result.totalElements());
        assertEquals(id, result.content().getFirst().id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"severity=HIGH", "status=INVESTIGATING"})
    void titleWithOneFilterExcludesOtherMatchingTitles(String filter) {
        patch(Status.INVESTIGATING);
        api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", "LOW"))
                .retrieve().toBodilessEntity();
        var result = api.get().uri("?title={term}&" + filter, title)
                .retrieve().body(IncidentPageResponse.class);
        assertEquals(1, result.totalElements());
        assertEquals(id, result.content().getFirst().id());
    }

    @Test
    void titleSearchCombinesBothFiltersWithSortingAndPageCounts() {
        patch(Status.INVESTIGATING);
        for (String level : new String[]{"HIGH", "HIGH", "LOW"}) {
            api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", level))
                    .retrieve().toBodilessEntity();
        }
        var expected = database.queryForList("""
                select id from incidents where title = ? and severity = 'HIGH' and status = 'OPEN'
                order by created_at asc, id asc
                """, UUID.class, title);
        assertEquals(2, expected.size());
        for (int page = 0; page < 2; page++) {
            var result = api.get().uri("?title={term}&severity=HIGH&status=OPEN&sortDir=asc&size=1&page={page}",
                    title, page).retrieve().body(IncidentPageResponse.class);
            assertEquals(2, result.totalElements());
            assertEquals(2, result.totalPages());
            assertEquals(expected.get(page), result.content().getFirst().id());
        }
    }

    @Test
    void titleSearchTreatsPercentAndUnderscoreLiterally() {
        api.post().body(Map.of("title", title + " 50%_Timeout", "serviceName", "lifecycle-test", "severity", "LOW"))
                .retrieve().toBodilessEntity();
        var match = api.get().uri("?title={term}&severity=LOW", title + " 50%_time")
                .retrieve().body(IncidentPageResponse.class);
        assertEquals(1, match.totalElements());
        var missing = api.get().uri("?title={term}&status=OPEN", title + " 50%timeout")
                .retrieve().body(IncidentPageResponse.class);
        assertEquals(0, missing.totalElements());
        assertTrue(missing.content().isEmpty());
    }

    @Test
    void blankTitleLeavesStatusFilterInPlace() {
        var result = api.get().uri("?title={term}&status=OPEN", "   ")
                .retrieve().body(IncidentPageResponse.class);
        assertEquals(database.queryForObject("select count(*) from incidents where status = 'OPEN'", Long.class),
                result.totalElements());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void filtersByStatusWithOptionalSeverity(boolean includeSeverity) {
        patch(Status.INVESTIGATING);
        for (String level : new String[]{"HIGH", "LOW", "HIGH"}) {
            api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", level))
                    .retrieve().toBodilessEntity();
        }
        String filter = includeSeverity ? "status=OPEN&severity=HIGH" : "status=OPEN";
        String where = includeSeverity ? "status = 'OPEN' and severity = 'HIGH'" : "status = 'OPEN'";
        long count = database.queryForObject("select count(*) from incidents where " + where, Long.class);
        var expected = database.queryForList("select id from incidents where " + where
                + " order by updated_at desc, id desc limit 2", UUID.class);
        for (int page = 0; page < 2; page++) {
            var result = api.get().uri("?" + filter + "&sortBy=updatedAt&sortDir=desc&page={page}&size=1", page)
                    .retrieve().body(IncidentPageResponse.class);
            assertEquals(count, result.totalElements());
            assertEquals(count, result.totalPages());
            assertEquals(1, result.content().size());
            var incident = result.content().getFirst();
            assertEquals(expected.get(page), incident.id());
            assertEquals(Status.OPEN, incident.status());
            if (includeSeverity) {
                assertEquals(Severity.HIGH, incident.severity());
            }
        }
    }

    @Test
    void filtersBeforeSortingPagingAndCounting() {
        for (String severity : new String[]{"HIGH", "LOW"}) {
            api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", severity))
                    .retrieve().toBodilessEntity();
        }
        long count = database.queryForObject(
                "select count(*) from incidents where severity = 'HIGH'", Long.class);
        var expected = database.queryForList(
                "select id from incidents where severity = 'HIGH' order by title asc, id asc limit 2", UUID.class);
        for (int page = 0; page < 2; page++) {
            var result = api.get().uri("?severity=HIGH&sortBy=title&sortDir=asc&page={page}&size=1", page)
                    .retrieve().body(IncidentPageResponse.class);
            assertEquals(count, result.totalElements());
            assertEquals(count, result.totalPages());
            assertEquals(1, result.content().size());
            assertEquals(Severity.HIGH, result.content().getFirst().severity());
            assertEquals(expected.get(page), result.content().getFirst().id());
        }
    }

    @Test
    void consecutivePagesMatchPostgresOrderAndTotals() {
        api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", "LOW"))
                .retrieve().toBodilessEntity();
        var expected = database.queryForList(
                "select id from incidents order by created_at desc, id desc limit 2", UUID.class);
        long count = database.queryForObject("select count(*) from incidents", Long.class);
        for (int page = 0; page < 2; page++) {
            var result = api.get().uri("?page={page}&size=1", page)
                    .retrieve().body(IncidentPageResponse.class);
            assertEquals(page, result.page());
            assertEquals(1, result.size());
            assertEquals(count, result.totalElements());
            assertEquals(count, result.totalPages());
            assertEquals(1, result.content().size());
            assertEquals(expected.get(page), result.content().getFirst().id());
        }
        var beyond = api.get().uri("?page={page}&size=1", count)
                .retrieve().body(IncidentPageResponse.class);
        assertTrue(beyond.content().isEmpty());
        assertEquals(count, beyond.totalElements());
    }

    @ParameterizedTest
    @CsvSource({
            "title, asc, title asc, id asc",
            "serviceName, DESC, service_name desc, id desc",
            "createdAt, ASC, created_at asc, id asc",
            "updatedAt, desc, updated_at desc, id desc"
    })
    void sortingMatchesDatabaseAcrossPages(String field, String direction, String order, String tieBreaker) {
        api.post().body(Map.of("title", title, "serviceName", "lifecycle-test", "severity", "LOW"))
                .retrieve().toBodilessEntity();
        // SQL ordering comes only from the fixed test cases above.
        var expected = database.queryForList(
                "select id from incidents order by " + order + ", " + tieBreaker + " limit 2", UUID.class);
        for (int page = 0; page < 2; page++) {
            var result = api.get().uri("?page={page}&size=1&sortBy={field}&sortDir={dir}",
                    page, field, direction).retrieve().body(IncidentPageResponse.class);
            assertEquals(expected.get(page), result.content().getFirst().id());
        }
    }

    @Test
    void requiresCredentialsAndRestrictsViewerWrites() {
        assertThrows(HttpClientErrorException.Unauthorized.class, () ->
                api.get().headers(h -> h.setBearerAuth("invalid")).retrieve().toBodilessEntity());
        api.get().headers(h -> h.setBearerAuth(VIEWER)).retrieve().toBodilessEntity();
        assertThrows(HttpClientErrorException.Forbidden.class, () ->
                api.delete().uri("/{id}", id).headers(h -> h.setBearerAuth(VIEWER)).retrieve().toBodilessEntity());
    }

    @Test
    void historyRecordsOnlyCommittedChanges() {
        patch(Status.INVESTIGATING);
        patch(Status.INVESTIGATING);
        assertThrows(HttpClientErrorException.Conflict.class, () -> patch(Status.CLOSED));
        var changes = api.get().uri("/{id}/history", id).retrieve().body(Incident.Change[].class);
        assertEquals(2, changes.length);
        assertEquals(Status.OPEN, changes[0].newStatus());
        assertEquals(Status.OPEN, changes[1].previousStatus());
        assertEquals(Status.INVESTIGATING, changes[1].newStatus());
        api.delete().uri("/{id}", id).retrieve().toBodilessEntity();
        assertEquals(0, database.queryForObject(
                "select count(*) from incident_history where incident_id = ?", Integer.class, id));
    }

    @Test
    void persistsEachForwardTransitionAndPreservesCreationTime() {
        Snapshot previous = stored();
        for (Status next : new Status[]{Status.INVESTIGATING, Status.RESOLVED, Status.CLOSED}) {
            IncidentResponse response = patch(next);
            Snapshot current = stored();
            assertEquals(next, current.status());
            assertEquals(previous.createdAt(), current.createdAt());
            assertTrue(current.updatedAt().isAfter(previous.updatedAt()));
            assertEquals(title, response.title());
            assertEquals(id, response.id());
            previous = current;
        }
    }

    @Test
    void rejectedTransitionLeavesStoredIncidentUnchanged() {
        patch(Status.INVESTIGATING);
        Snapshot before = stored();
        var conflict = assertThrows(HttpClientErrorException.Conflict.class, () -> patch(Status.CLOSED));
        assertTrue(conflict.getResponseBodyAsString().contains(
                "Cannot change incident status from INVESTIGATING to CLOSED"));
        assertEquals(before, stored());
    }

    @Test
    void repeatedPatchKeepsTheSameStoredTimestamp() {
        patch(Status.INVESTIGATING);
        Snapshot before = stored();
        IncidentResponse retry = patch(Status.INVESTIGATING);
        assertEquals(before, stored());
        assertEquals(before.updatedAt(), retry.updatedAt());
    }

    private IncidentResponse patch(Status status) {
        var response = api.patch().uri("/{id}/status", id).body(Map.of("status", status))
                .retrieve().toEntity(IncidentResponse.class);
        assertEquals(OK, response.getStatusCode());
        assertEquals(status, response.getBody().status());
        return response.getBody();
    }

    private record Snapshot(Status status, Instant createdAt, Instant updatedAt) {}

    private Snapshot stored() {
        return database.queryForObject(
                "select status, created_at, updated_at from incidents where id = ?",
                (row, index) -> new Snapshot(Status.valueOf(row.getString("status")),
                        row.getTimestamp("created_at").toInstant(),
                        row.getTimestamp("updated_at").toInstant()), id);
    }
}
