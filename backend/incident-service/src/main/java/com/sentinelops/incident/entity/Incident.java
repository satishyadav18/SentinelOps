
package com.sentinelops.incident.entity;

import com.sentinelops.incident.exception.InvalidStatusTransitionException;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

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

    @Embeddable
    public record Change(@Enumerated(EnumType.STRING) Status previousStatus,
                         @Enumerated(EnumType.STRING) Status newStatus, Instant changedAt) {}

    @ElementCollection
    @CollectionTable(name = "incident_history", joinColumns = @JoinColumn(name = "incident_id"))
    @OrderColumn(name = "change_number")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private List<Change> history = new ArrayList<>();

    public List<Change> getHistory() {
        return List.copyOf(history);
    }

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
        history.add(new Change(null, status, now));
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

    public boolean transitionTo(Status next) {
        if (status == next) {
            return false;
        }

        boolean allowed = switch (status) {
            case OPEN -> next == Status.INVESTIGATING;
            case INVESTIGATING -> next == Status.RESOLVED;
            case RESOLVED -> next == Status.CLOSED;
            case CLOSED -> false;
        };
        if (!allowed) {
            throw new InvalidStatusTransitionException(status, next);
        }
        history.add(new Change(status, next, Instant.now()));
        status = next;
        return true;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
