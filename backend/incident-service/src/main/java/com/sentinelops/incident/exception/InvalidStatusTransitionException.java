package com.sentinelops.incident.exception;

import com.sentinelops.incident.entity.Incident.Status;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(Status current, Status requested) {
        super("Cannot change incident status from " + current + " to " + requested);
    }
}
