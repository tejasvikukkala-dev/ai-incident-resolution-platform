package com.incidentresolution;
import com.incidentresolution.common.config.SecurityConfig;
import com.incidentresolution.auth.config.OidcConfiguration;
import com.incidentresolution.auth.repository.UserAccountRepository;
import com.incidentresolution.auth.entity.UserAccount;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(controllers=OidcSecurityWebTest.Probe.class,properties={"app.security.mode=oidc","app.security.audience=api","spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example","spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://issuer.example/jwks"})
@Import({SecurityConfig.class,OidcConfiguration.class,OidcSecurityWebTest.Probe.class})
class OidcSecurityWebTest {
 @Autowired MockMvc mvc;
 @MockBean JwtDecoder decoder;
 @MockBean UserAccountRepository users;
 @RestController static class Probe {
  @GetMapping("/api/v1/probe") String read(){return "ok";}
  @PostMapping("/api/v1/probe") String write(){return "ok";}
 }
 void token(String role){
  var jwt=Jwt.withTokenValue("valid").header("alg","RS256").subject("immutable-subject").audience(List.of("api")).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).claim("roles",List.of(role)).build();
  when(decoder.decode("valid")).thenReturn(jwt);
  var user=new UserAccount();user.setUsername("immutable-subject");user.setId(UUID.randomUUID());when(users.findByUsername("immutable-subject")).thenReturn(Optional.of(user));
 }
 @Test void bearerReadAllowedForProvisionedViewer()throws Exception{token("VIEWER");mvc.perform(get("/api/v1/probe").header("Authorization","Bearer valid")).andExpect(status().isOk());}
 @Test void viewerCannotWrite()throws Exception{token("VIEWER");mvc.perform(post("/api/v1/probe").header("Authorization","Bearer valid")).andExpect(status().isForbidden());}
 @Test void sreBearerWriteDoesNotRequireCookieCsrf()throws Exception{token("SRE");mvc.perform(post("/api/v1/probe").header("Authorization","Bearer valid")).andExpect(status().isOk());}
 @Test void unknownAccountFailsClosed()throws Exception{token("ADMIN");when(users.findByUsername("immutable-subject")).thenReturn(Optional.empty());mvc.perform(get("/api/v1/probe").header("Authorization","Bearer valid")).andExpect(status().isUnauthorized());}
 @Test void unknownRoleCannotRead()throws Exception{token("USER");mvc.perform(get("/api/v1/probe").header("Authorization","Bearer valid")).andExpect(status().isForbidden());}
 @Test void basicAuthenticationNotAccepted()throws Exception{mvc.perform(get("/api/v1/probe").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic("user","test-fixture"))).andExpect(status().isUnauthorized());}
}
