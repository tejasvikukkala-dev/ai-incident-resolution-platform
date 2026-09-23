package com.incidentresolution.auth.repository;

import com.incidentresolution.auth.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import com.incidentresolution.auth.entity.UserRoleId;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRoleId> {
    java.util.List<UserRole> findByUserId(UUID userId);
}
