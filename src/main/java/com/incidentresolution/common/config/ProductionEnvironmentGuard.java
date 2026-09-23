package com.incidentresolution.common.config;

import java.net.URI;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/** Runs after configuration loading, before connections or workers. Never prints secret values. */
public final class ProductionEnvironmentGuard implements EnvironmentPostProcessor, Ordered {
    @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE + 20; }
    @Override public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication app) { validate(env); }
    public static void validate(ConfigurableEnvironment env) {
        var profiles=Set.of(env.getActiveProfiles());
        if (!profiles.contains("prod")) return;
        require(Collections.disjoint(profiles,Set.of("dev","local","test")),"Production cannot be combined with non-production profiles");
        for (String key:List.of("DB_URL","DB_USERNAME","DB_PASSWORD","REDIS_HOST","REDIS_PORT","REDIS_USERNAME","REDIS_PASSWORD","KAFKA_BOOTSTRAP_SERVERS","KAFKA_SASL_JAAS_CONFIG","OIDC_ISSUER_URI","OIDC_JWK_SET_URI","OIDC_AUDIENCE","OLLAMA_BASE_URL"))
            require(env.getProperty(key)!=null&&!env.getProperty(key).isBlank(),"Missing required production setting: "+key);
        require(env.getProperty("DB_URL").startsWith("jdbc:postgresql://")&&env.getProperty("DB_URL").contains("sslmode=verify-full"),"Production PostgreSQL requires sslmode=verify-full");
        for(String key:List.of("OIDC_ISSUER_URI","OIDC_JWK_SET_URI")) {
            URI uri=URI.create(env.getProperty(key));require("https".equals(uri.getScheme())&&uri.getHost()!=null&&uri.getUserInfo()==null,"OIDC endpoints require HTTPS");
        }
        require("oidc".equals(env.getProperty("app.security.mode")),"Production requires OIDC authentication");
        require(!env.getProperty("app.remediation.enabled",Boolean.class,false),"Production remediation remains disabled in Phase 7");
        require("simulated".equals(env.getProperty("app.remediation.provider","simulated")),"The Kubernetes provider is validated for local use only");
        require(!env.getProperty("spring.flyway.enabled",Boolean.class,true),"Production migrations require a separate reviewed release step");
        require("validate".equals(env.getProperty("spring.jpa.hibernate.ddl-auto")),"Production Hibernate must only validate the schema");
        require("SASL_SSL".equals(env.getProperty("spring.kafka.properties.security.protocol")),"Production Kafka requires SASL_SSL");
        require(env.getProperty("spring.data.redis.ssl.enabled",Boolean.class,false),"Production Redis requires TLS");
    }
    private static void require(boolean condition,String message) { if(!condition) throw new IllegalStateException(message); }
}
