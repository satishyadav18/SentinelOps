package com.sentinelops.incident.exception;

import com.sentinelops.incident.entity.Incident;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.exc.InvalidFormatException;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String message,
            String path,
            Map<String, String> fieldErrors
    ) {}

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleParameterValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        if (exception.isForReturnValue()) {
            throw exception;
        }
        Map<String, String> fields = new LinkedHashMap<>();
        for (var result : exception.getParameterValidationResults()) {
            String name = result.getMethodParameter().getParameterName();
            for (var error : result.getResolvableErrors()) {
                fields.putIfAbsent(name, error.getDefaultMessage());
            }
        }
        return badRequest(request, "Invalid request parameters", fields);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        if (exception.getRequiredType() == Incident.Severity.class) {
            return invalidSeverity(request);
        }
        if (exception.getRequiredType() == Incident.Status.class) {
            return invalidStatus(request);
        }
        String message = exception.getRequiredType() == UUID.class
                ? "Incident ID must be a valid UUID"
                : "Invalid request parameter";
        return badRequest(request, message, Map.of(exception.getName(), message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        if (exception.getCause() instanceof InvalidFormatException format
                && format.getTargetType() == Incident.Severity.class) {
            return invalidSeverity(request);
        }
        if (exception.getCause() instanceof InvalidFormatException format
                && format.getTargetType() == Incident.Status.class) {
            return invalidStatus(request);
        }
        return badRequest(request, "Malformed or unreadable JSON request body", Map.of());
    }

    private ResponseEntity<ApiErrorResponse> invalidStatus(HttpServletRequest request) {
        String allowed = Arrays.toString(Incident.Status.values());
        return badRequest(request, "Invalid status",
                Map.of("status", "Status must be one of " + allowed));
    }

    private ResponseEntity<ApiErrorResponse> invalidSeverity(HttpServletRequest request) {
        String allowed = Arrays.toString(Incident.Severity.values());
        return badRequest(request, "Invalid severity",
                Map.of("severity", "Severity must be one of " + allowed));
    }

    private ResponseEntity<ApiErrorResponse> badRequest(
            HttpServletRequest request, String message, Map<String, String> fields) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                Instant.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), fields));
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleStatusConflict(
            InvalidStatusTransitionException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.CONFLICT;
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                Map.of()
        ));
    }

    @ExceptionHandler(IncidentNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleIncidentNotFound(
            IncidentNotFoundException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.NOT_FOUND;
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                Map.of()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (var error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }

        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation Failed",
                "Invalid request data",
                request.getRequestURI(),
                fieldErrors
        ));
    }
}
