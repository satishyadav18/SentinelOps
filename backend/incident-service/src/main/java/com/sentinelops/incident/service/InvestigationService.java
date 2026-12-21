package com.sentinelops.incident.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class InvestigationService {
    private final JdbcTemplate db;
    private final IncidentService incidents;
    private final RestClient client;
    private final ObjectMapper json;

    public InvestigationService(JdbcTemplate db, IncidentService incidents, ObjectMapper json,
            @Value("${INVESTIGATION_KEY:}") String key,
            @Value("${ANALYZER_URL:http://127.0.0.1:8000}") String url) {
        this.db = db;
        this.incidents = incidents;
        this.json = json;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        client = RestClient.builder().baseUrl(url).requestFactory(factory)
                .defaultHeader("Authorization", "Bearer " + key).build();
    }

    public record Investigation(UUID id, Instant createdAt, String state, JsonNode findings) {}

    public List<Investigation> list(UUID id) {
        incidents.getIncidentById(id);
        return db.query("""
                select id,created_at,state,findings from investigations
                where incident_id=? order by created_at desc limit 50
                """, (row, i) -> new Investigation(row.getObject(1, UUID.class),
                row.getTimestamp(2).toInstant(), row.getString(3),
                row.getString(4) == null ? null : json.readTree(row.getString(4))), id);
    }

    public Investigation run(UUID id, UUID job, String logs) {
        var incident = incidents.getIncidentById(id);
        db.update("update investigations set state='FAILED' where incident_id=? and state='RUNNING' and created_at < now() - interval '2 minutes'", id);
        try {
            int claimed = db.update("""
                    insert into investigations(id,incident_id,state) values (?,?,'RUNNING')
                    on conflict (id) do update set state='RUNNING', created_at=now()
                    where investigations.state='FAILED'
                    """, job, id);
            if (claimed == 0) {
                return list(id).stream().filter(item -> item.id().equals(job)).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Existing investigation"));
            }
        } catch (DuplicateKeyException conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already investigating");
        }
        try {
            var request = Map.of("incident_id", id, "title", incident.title(), "severity", incident.severity(),
                    "description", incident.description() == null ? "" : incident.description(),
                    "service", incident.serviceName(), "logs", logs == null ? "" : logs);
            JsonNode result = client.post().uri("/api/v1/investigations")
                    .header("X-Request-ID", job.toString()).body(request).retrieve().body(JsonNode.class);
            if (result == null || !result.path("evidence").isArray() || !result.path("actions").isArray()) {
                throw new RestClientException("Invalid analysis");
            }
            Instant at = db.queryForObject("""
                    update investigations set state='COMPLETED', findings=cast(? as jsonb)
                    where id=? returning created_at
                    """, (r, i) -> r.getTimestamp(1).toInstant(), result.toString(), job);
            return new Investigation(job, at, "COMPLETED", result);
        } catch (RestClientException ex) {
            db.update("update investigations set state='FAILED' where id=?", job);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Analysis unavailable");
        }
    }
}
