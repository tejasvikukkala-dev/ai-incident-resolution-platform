package com.incidentresolution.auth.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class UserRoleId implements Serializable {
    private UUID userId;
    private UUID roleId;
    public UserRoleId() {}
    public UserRoleId(UUID userId, UUID roleId) { this.userId = userId; this.roleId = roleId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getRoleId() { return roleId; }
    public void setRoleId(UUID roleId) { this.roleId = roleId; }
    @Override public boolean equals(Object other) {
        return other instanceof UserRoleId id && Objects.equals(userId, id.userId) && Objects.equals(roleId, id.roleId);
    }
    @Override public int hashCode() { return Objects.hash(userId, roleId); }
}
