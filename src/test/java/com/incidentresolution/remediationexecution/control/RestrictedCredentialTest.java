package com.incidentresolution.remediationexecution.control;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.*;
class RestrictedCredentialTest {
 @TempDir Path temp;ObjectMapper json=new ObjectMapper();RemediationSettings settings;Path config,token,ca;
 @BeforeEach void setup()throws Exception{temp=temp.toRealPath();config=temp.resolve("restricted.json");token=temp.resolve("token");ca=temp.resolve("ca.crt");settings=new RemediationSettings();settings.setKubeconfig(config.toString());write(token,jwt(RestrictedKubernetesClient.IDENTITY,Instant.now().plusSeconds(300).getEpochSecond()));write(ca,"test CA");write(config,json.writeValueAsString(Map.of("current-context","docker-desktop","contexts",List.of(Map.of("name","docker-desktop","context",Map.of("cluster","local","user","incident-remediator","namespace","incident-demo"))),"clusters",List.of(Map.of("name","local","cluster",Map.of("server",settings.getEndpoint(),"certificate-authority",ca.toString()))),"users",List.of(Map.of("name","incident-remediator","user",Map.of("tokenFile",token.toString()))))));}
 void write(Path p,String content)throws Exception{Files.writeString(p,content);Files.setPosixFilePermissions(p,PosixFilePermissions.fromString("rw-------"));}
 String jwt(String sub,long expiry)throws Exception{return "header."+Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(Map.of("sub",sub,"exp",expiry)))+".signature";}
 RestrictedKubernetesClient loader(){return new RestrictedKubernetesClient(settings,json);}
 @Test void explicitTokenOnlyConfiguration(){var c=loader().configuration();assertThat(c.getMasterUrl()).isEqualTo(settings.getEndpoint()+"/");assertThat(c.getOauthToken()).isNotBlank();assertThat(c.getClientCertData()).isNull();assertThat(c.getClientKeyData()).isNull();assertThat(c.getRequestRetryBackoffLimit()).isZero();assertThat(c.isTrustCerts()).isFalse();}
 @Test void absentRestrictedFileNeverUsesAmbientKubeconfig()throws Exception{Files.delete(config);assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void adminIdentityRejectedEvenIfFileNamedRestricted()throws Exception{write(token,jwt("kubernetes-admin",Instant.now().plusSeconds(300).getEpochSecond()));assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void expiredCredentialRejected()throws Exception{write(token,jwt(RestrictedKubernetesClient.IDENTITY,1));assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void externalEndpointRejected()throws Exception{write(config,Files.readString(config).replace(settings.getEndpoint(),"https://example.com:6443"));settings.setEndpoint("https://example.com:6443");assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void executablePluginRejected()throws Exception{var root=json.readTree(Files.readString(config));((com.fasterxml.jackson.databind.node.ObjectNode)root.path("users").get(0).path("user")).putObject("exec").put("command","malicious");write(config,root.toString());assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void permissiveTokenFileRejected()throws Exception{Files.setPosixFilePermissions(token,PosixFilePermissions.fromString("rw-r--r--"));assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
 @Test void nonLocalContextRejected()throws Exception{write(config,Files.readString(config).replace("docker-desktop","production"));assertThatThrownBy(()->loader().configuration()).hasMessage("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
}
