package com.incidentresolution.common.model;

import java.util.UUID;

public record Actor(UUID userId, String name) {
    public static Actor system(String service) { return new Actor(null, "system:" + service); }
}
