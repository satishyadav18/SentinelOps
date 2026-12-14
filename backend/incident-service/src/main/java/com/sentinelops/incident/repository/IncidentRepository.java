
package com.sentinelops.incident.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sentinelops.incident.entity.Incident;

public interface IncidentRepository
        extends JpaRepository<Incident, UUID> {

}
