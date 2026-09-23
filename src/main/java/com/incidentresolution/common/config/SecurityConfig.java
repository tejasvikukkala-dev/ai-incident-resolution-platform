package com.incidentresolution.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper, org.springframework.core.env.Environment environment,
        org.springframework.beans.factory.ObjectProvider<org.springframework.core.convert.converter.Converter<org.springframework.security.oauth2.jwt.Jwt,org.springframework.security.authentication.AbstractAuthenticationToken>> oidcConverter) throws Exception {
        boolean oidc="oidc".equals(environment.getProperty("app.security.mode","basic"));
        // CSRF remains enabled. The CSRF endpoint issues a session-bound token; authentication is still HTTP Basic.
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/actuator/prometheus").hasAnyRole("ADMIN","METRICS")
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/integrations/prometheus/alerts").hasRole("INGESTOR")
                .requestMatchers("/api/v1/audit/**", "/api/v1/operations/audit/**").hasAnyRole("ADMIN", "SRE")
                .requestMatchers("/api/v1/runbooks/*/approve", "/api/v1/runbooks/*/reject").hasAnyRole("ADMIN", "APPROVER")
                .requestMatchers("/api/v1/approvals/**").hasAnyRole("ADMIN", "APPROVER")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/**").hasAnyRole("ADMIN", "SRE")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/v1/**").hasAnyRole("ADMIN", "SRE")
                .anyRequest().hasAnyRole("ADMIN","SRE","DEVELOPER","APPROVER","VIEWER"))
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/integrations/prometheus/alerts"))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(basic -> basic.authenticationEntryPoint((request, response, exception) -> {
                response.setHeader("WWW-Authenticate", "Basic realm=\"incident-resolution\"");
                writeError(response, mapper, HttpStatus.UNAUTHORIZED, "Authentication is required");
            }))
            .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, exception) ->
                writeError(response, mapper, HttpStatus.FORBIDDEN, "Access is denied")));
        if(oidc) {
            http.httpBasic(basic->basic.disable());
            http.oauth2ResourceServer(resource->resource.jwt(jwt->jwt.jwtAuthenticationConverter(oidcConverter.getObject())));
            // Only explicit bearer credentials are accepted in this mode; cookies never authorize requests.
            http.csrf(csrf->csrf.ignoringRequestMatchers(request->request.getHeader("Authorization")!=null&&request.getHeader("Authorization").startsWith("Bearer ")));
        }
        if(oidc) http.headers(headers->headers.contentSecurityPolicy(csp->csp.policyDirectives("default-src 'none'; frame-ancestors 'none'")));
        return http.build();
    }

    private static void writeError(HttpServletResponse response, ObjectMapper mapper,
                                   HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(status, message));
    }
}
