package com.incidentresolution.common.security;

import com.incidentresolution.auth.repository.UserAccountRepository;
import com.incidentresolution.common.model.Actor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class ActorResolver {
    private final UserAccountRepository users;
    public ActorResolver(UserAccountRepository users) { this.users = users; }
    public Actor current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String name = auth == null ? "system" : auth.getName();
        return new Actor(users.findByUsername(name).map(user -> user.getId()).orElse(null), name);
    }
}
