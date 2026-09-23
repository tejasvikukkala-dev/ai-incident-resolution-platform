package com.incidentresolution.auth.config;

import com.incidentresolution.auth.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
public class AuthenticationConfig {
    @Bean
    @Profile("dev & !prod")
    UserDetailsService developmentUsers(@Value("${app.dev.username}") String username,
                                       @Value("${app.dev.password}") String password,
                                       @Value("${METRICS_PASSWORD:}") String metricsPassword,
                                       @Value("${MONITORING_WEBHOOK_PASSWORD:}") String webhookPassword,
                                       PasswordEncoder encoder) {
        var manager=new InMemoryUserDetailsManager(User.withUsername(username).password(encoder.encode(password)).roles("ADMIN").build());
        if(!metricsPassword.isBlank())manager.createUser(User.withUsername("metrics").password(encoder.encode(metricsPassword)).roles("METRICS").build());
        if(!webhookPassword.isBlank())manager.createUser(User.withUsername("monitoring-ingestor").password(encoder.encode(webhookPassword)).roles("INGESTOR").build());
        return manager;
    }

    @Bean
    @Profile("!dev & !prod")
    UserDetailsService databaseUsers(UserAccountRepository users, UserRoleRepository assignments,
                                    RoleRepository roles) {
        return username -> {
            var account = users.findByUsername(username)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .filter(user -> user.getHashedPassword() != null)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
            var roleIds = assignments.findByUserId(account.getId()).stream()
                .map(assignment -> assignment.getRoleId()).toList();
            String[] authorities = roles.findAllById(roleIds).stream()
                .map(role -> "ROLE_" + role.getName()).toArray(String[]::new);
            return User.withUsername(account.getUsername()).password(account.getHashedPassword())
                .authorities(authorities).build();
        };
    }
}
