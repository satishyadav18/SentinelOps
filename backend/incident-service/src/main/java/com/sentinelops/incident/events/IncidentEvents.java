package com.sentinelops.incident.events;

import com.sentinelops.incident.exception.IncidentNotFoundException;
import com.sentinelops.incident.service.InvestigationService;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
@Profile("events")
public class IncidentEvents {
    static final String TOPIC = "sentinelops.investigation.requested.v1";
    private static final Logger log = LoggerFactory.getLogger(IncidentEvents.class);
    private final JdbcTemplate db;
    private final KafkaTemplate<String, String> kafka;
    private final InvestigationService investigations;

    public IncidentEvents(JdbcTemplate db, KafkaTemplate<String, String> kafka,
                          InvestigationService investigations) {
        this.db = db;
        this.kafka = kafka;
        this.investigations = investigations;
    }

    @Bean
    org.apache.kafka.clients.admin.NewTopic investigationsTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    org.apache.kafka.clients.admin.NewTopic failedInvestigationsTopic() {
        return TopicBuilder.name(TOPIC + "-dlt").partitions(1).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler eventErrors() {
        var recoverer = new DeadLetterPublishingRecoverer(kafka);
        recoverer.setFailIfSendResultIsError(true);
        return new DefaultErrorHandler(recoverer, new FixedBackOff(2000, 2));
    }

    private record Pending(UUID id, UUID incidentId) {}

    @Scheduled(fixedDelay = 2000)
    void publishPending() {
        var events = db.query("""
                select id, incident_id from investigation_outbox
                where sent_at is null order by queued_at limit 10
                """, (row, i) -> new Pending(row.getObject(1, UUID.class), row.getObject(2, UUID.class)));
        for (Pending event : events) {
            try {
                kafka.send(TOPIC, event.id().toString(), event.incidentId().toString()).get(5, TimeUnit.SECONDS);
                db.update("update investigation_outbox set sent_at=now() where id=?", event.id());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException ex) {
                log.warn("Investigation event {} remains queued", event.id());
                return;
            }
        }
    }

    @KafkaListener(topics = TOPIC, groupId = "sentinelops-investigator")
    void consume(ConsumerRecord<String, String> event) {
        UUID incidentId = UUID.fromString(event.value());
        UUID jobId = UUID.fromString(event.key());
        try {
            var result = investigations.run(incidentId, jobId, "");
            if ("RUNNING".equals(result.state())) {
                throw new IllegalStateException("Investigation is still running");
            }
        } catch (IncidentNotFoundException deleted) {
            log.info("Incident {} was deleted before investigation", incidentId);
        }
    }
}
