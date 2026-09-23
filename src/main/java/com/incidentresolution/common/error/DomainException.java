package com.incidentresolution.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class DomainException extends ResponseStatusException {
    public DomainException(HttpStatus status, String message) { super(status, message); }
    public static DomainException notFound(String name) { return new DomainException(HttpStatus.NOT_FOUND, name + " was not found"); }
    public static DomainException conflict(String message) { return new DomainException(HttpStatus.CONFLICT, message); }
    public static DomainException invalid(String message) { return new DomainException(HttpStatus.BAD_REQUEST, message); }
}
