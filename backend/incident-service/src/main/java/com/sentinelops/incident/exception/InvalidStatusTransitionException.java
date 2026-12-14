package com.sentinelops.incident.exception;

import com.sentinelops.incident.entity.Incident.Status;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(Status current, Status requested) {
        super("Cannot change incident status from " + current + " to " + requested);
    }
}
