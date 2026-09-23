package com.incidentresolution.auth.config;

import com.incidentresolution.auth.repository.UserAccountRepository;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
@ConditionalOnProperty(name="app.security.mode",havingValue="oidc")
public class OidcConfiguration {
    @Bean JwtDecoder jwtDecoder(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
                                @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwks,
                                @Value("${app.security.audience}") String audience) {
        var decoder=NimbusJwtDecoder.withJwkSetUri(jwks).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), audienceValidator(audience)));
        return decoder;
    }
    public static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        return jwt -> jwt.getAudience().contains(audience)?OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Required audience missing",null));
    }
    @Bean Converter<Jwt,AbstractAuthenticationToken> oidcAuthenticationConverter(UserAccountRepository users) {
        return new AccountConverter(users);
    }
    static final class AccountConverter implements Converter<Jwt,AbstractAuthenticationToken> {
        private final UserAccountRepository users;
        AccountConverter(UserAccountRepository users) { this.users=users; }
        @Override public AbstractAuthenticationToken convert(Jwt jwt) {
            // An immutable subject, never a mutable email/display-name, identifies the audit actor.
            var account=users.findByUsername(jwt.getSubject()).filter(u->Boolean.TRUE.equals(u.getIsActive()))
                .orElseThrow(()->new OAuth2AuthenticationException(new OAuth2Error("invalid_token","Account is not provisioned or is disabled",null)));
            return new JwtAuthenticationToken(jwt, authorities(jwt), account.getUsername());
        }
    }
    public static List<SimpleGrantedAuthority> authorities(Jwt jwt) {
        Object claim=jwt.getClaims().get("roles");
        if(!(claim instanceof Collection<?> values)) return List.of();
        Set<String> allowed=Set.of("ADMIN","SRE","DEVELOPER","APPROVER","VIEWER","METRICS","INGESTOR");
        return values.stream().filter(String.class::isInstance).map(String.class::cast).filter(allowed::contains).distinct().map(r->new SimpleGrantedAuthority("ROLE_"+r)).toList();
    }
}
