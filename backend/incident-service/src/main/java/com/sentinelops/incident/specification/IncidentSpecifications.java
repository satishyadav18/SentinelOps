package com.sentinelops.incident.specification;

import com.sentinelops.incident.entity.Incident;
import org.springframework.data.jpa.domain.Specification;

public final class IncidentSpecifications {
    private IncidentSpecifications() {}

    public static Specification<Incident> hasSeverity(Incident.Severity severity) {
        if (severity == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("severity"), severity);
    }

    public static Specification<Incident> hasStatus(Incident.Status status) {
        if (status == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Incident> titleContains(String title) {
        if (title == null || title.isBlank()) {
            return Specification.unrestricted();
        }
        String term = title.strip();
        // Locate treats % and _ as ordinary characters. Fold both strings in PostgreSQL.
        return (root, query, cb) -> cb.gt(
                cb.locate(cb.lower(root.get("title")), cb.lower(cb.literal(term))), 0);
    }
}
