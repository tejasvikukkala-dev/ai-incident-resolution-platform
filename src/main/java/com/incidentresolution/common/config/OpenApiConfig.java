package com.incidentresolution.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.web.bind.annotation.*;

@Configuration
public class OpenApiConfig {
    @Bean OpenAPI incidentApi() {
        return new OpenAPI().info(new Info().title("Incident Resolution API").version("2")
            .description("Phase 2: deterministic RCA and dry-run remediation only. Obtain a CSRF token from /api/v1/csrf before mutations; retain its session cookie."))
            .components(new Components().addSecuritySchemes("basicAuth",new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
            .addSecurityItem(new SecurityRequirement().addList("basicAuth"));
    }
    @Bean OperationCustomizer csrfDocumentation() {
        return (operation,method) -> {
            if (method.hasMethodAnnotation(PostMapping.class) || method.hasMethodAnnotation(PatchMapping.class))
                operation.addParametersItem(new Parameter().in("header").name("X-CSRF-TOKEN").required(true)
                    .description("Token from GET /api/v1/csrf; use the same session cookie").schema(new StringSchema()));
            return operation;
        };
    }
}
