package com.incidentresolution.auth.service;

/** Contract only; no business implementation. */
public interface AuthService {
    java.util.Optional<java.util.UUID> findActiveUserId(String username);
}
