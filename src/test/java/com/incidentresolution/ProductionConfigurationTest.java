package com.incidentresolution;
import com.incidentresolution.common.config.ProductionEnvironmentGuard;
import com.incidentresolution.auth.config.OidcConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.Jwt;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class ProductionConfigurationTest {
 private MockEnvironment valid(){
  var e=new MockEnvironment();e.setActiveProfiles("prod");
  for(String key:List.of("DB_USERNAME","DB_PASSWORD","REDIS_HOST","REDIS_PORT","REDIS_USERNAME","REDIS_PASSWORD","KAFKA_BOOTSTRAP_SERVERS","KAFKA_SASL_JAAS_CONFIG","OIDC_AUDIENCE","OLLAMA_BASE_URL"))e.setProperty(key,"fixture");
  e.setProperty("DB_URL","jdbc:postgresql://db/test?sslmode=verify-full");
  e.setProperty("OIDC_ISSUER_URI","https://issuer.example");e.setProperty("OIDC_JWK_SET_URI","https://issuer.example/jwks");
  e.setProperty("app.security.mode","oidc");e.setProperty("spring.flyway.enabled","false");e.setProperty("spring.jpa.hibernate.ddl-auto","validate");
  e.setProperty("spring.kafka.properties.security.protocol","SASL_SSL");e.setProperty("spring.data.redis.ssl.enabled","true");return e;
 }
 @Test void validProductionConfig(){assertThatCode(()->ProductionEnvironmentGuard.validate(valid())).doesNotThrowAnyException();}
 @Test void missingSecretFailsWithoutExposingValue(){var e=valid();e.setProperty("DB_PASSWORD","");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("DB_PASSWORD");}
 @Test void mixedProfilesRejected(){var e=valid();e.setActiveProfiles("prod","dev");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("combined");}
 @Test void productionRemediationCannotBeEnabled(){var e=valid();e.setProperty("app.remediation.enabled","true");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("disabled");}
 @Test void localKubernetesProviderRejectedInProduction(){var e=valid();e.setProperty("app.remediation.provider","kubernetes");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("local use");}
 @Test void automaticMigrationsRejected(){var e=valid();e.setProperty("spring.flyway.enabled","true");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("migrations");}
 @Test void plaintextRedisRejected(){var e=valid();e.setProperty("spring.data.redis.ssl.enabled","false");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("Redis");}
 @Test void unverifiedDatabaseTlsRejected(){var e=valid();e.setProperty("DB_URL","jdbc:postgresql://db/test");assertThatThrownBy(()->ProductionEnvironmentGuard.validate(e)).hasMessageContaining("verify-full");}
 @Test void developmentDoesNotRequireCloudSecrets(){assertThatCode(()->ProductionEnvironmentGuard.validate(new MockEnvironment())).doesNotThrowAnyException();}
 private Jwt jwt(List<String> audience,Object roles){return Jwt.withTokenValue("fixture").header("alg","RS256").subject("immutable-subject").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).audience(audience).claim("roles",roles).build();}
 @Test void wrongAudienceRejected(){assertThat(OidcConfiguration.audienceValidator("api").validate(jwt(List.of("other"),List.of("ADMIN"))).hasErrors()).isTrue();}
 @Test void correctAudienceAccepted(){assertThat(OidcConfiguration.audienceValidator("api").validate(jwt(List.of("api"),List.of("VIEWER"))).hasErrors()).isFalse();}
 @Test void unknownRolesDoNotGrantPermissions(){assertThat(OidcConfiguration.authorities(jwt(List.of("api"),List.of("VIEWER","cluster-admin","ROLE_ADMIN")))).extracting(Object::toString).containsExactly("ROLE_VIEWER");}
 @Test void malformedRolesDoNotGrantPermissions(){assertThat(OidcConfiguration.authorities(jwt(List.of("api"),"ADMIN"))).isEmpty();}
}
