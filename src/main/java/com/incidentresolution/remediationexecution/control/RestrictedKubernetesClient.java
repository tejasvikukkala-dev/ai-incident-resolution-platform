package com.incidentresolution.remediationexecution.control;

import com.fasterxml.jackson.databind.*;
import io.fabric8.kubernetes.client.*;
import io.fabric8.kubernetes.api.model.authentication.SelfSubjectReviewBuilder;
import io.fabric8.kubernetes.api.model.authorization.v1.SelfSubjectAccessReviewBuilder;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Component;

/** Deliberately does not use Config.autoConfigure/fromKubeconfig, exec plugins, or ambient credentials. */
@Component
public class RestrictedKubernetesClient {
    public static final String IDENTITY="system:serviceaccount:incident-demo:incident-remediator";
    private final RemediationSettings settings; private final ObjectMapper json;
    public RestrictedKubernetesClient(RemediationSettings settings,ObjectMapper json){this.settings=settings;this.json=json;}
    Config configuration(){
        try {
            Path configPath=Path.of(settings.getKubeconfig()).toAbsolutePath().normalize(); privateFile(configPath);
            JsonNode root=json.readTree(Files.readString(configPath));
            require("docker-desktop".equals(root.path("current-context").asText()));
            for(String field:List.of("contexts","clusters","users"))require(root.path(field).isArray()&&root.path(field).size()==1);
            var context=root.path("contexts").get(0);var cluster=root.path("clusters").get(0);var user=root.path("users").get(0);
            require("docker-desktop".equals(context.path("name").asText()));
            require(cluster.path("name").asText().equals(context.path("context").path("cluster").asText()));
            require("incident-remediator".equals(user.path("name").asText())&&user.path("name").asText().equals(context.path("context").path("user").asText()));
            require("incident-demo".equals(context.path("context").path("namespace").asText()));
            var c=cluster.path("cluster");var u=user.path("user");
            require(c.size()==2&&c.has("server")&&c.has("certificate-authority"));
            require(u.size()==1&&u.has("tokenFile"));
            String endpoint=c.path("server").asText();URI uri=URI.create(endpoint);
            require(endpoint.equals(settings.getEndpoint())&&"https".equals(uri.getScheme())&&"127.0.0.1".equals(uri.getHost())&&uri.getPort()>0&&uri.getUserInfo()==null&&uri.getQuery()==null&&uri.getFragment()==null&&(uri.getPath().isEmpty()||uri.getPath().equals("/")));
            Path tokenPath=Path.of(u.path("tokenFile").asText()).toAbsolutePath().normalize();Path ca=Path.of(c.path("certificate-authority").asText()).toAbsolutePath().normalize();
            require(tokenPath.getParent().equals(configPath.getParent())&&ca.getParent().equals(configPath.getParent()));
            privateFile(tokenPath);privateFile(ca);
            String token=Files.readString(tokenPath).strip();var claims=json.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
            require(IDENTITY.equals(claims.path("sub").asText())&&claims.path("exp").asLong()>Instant.now().plusSeconds(10).getEpochSecond());
            Config result=new ConfigBuilder().withAutoConfigure(false).withMasterUrl(endpoint).withNamespace("incident-demo")
                .withTrustCerts(false).withCaCertFile(ca.toString()).withOauthToken(token).withConnectionTimeout(2000).withRequestTimeout(5000)
                .withRequestRetryBackoffLimit(0).withHttpProxy(null).withHttpsProxy(null).withNoProxy("127.0.0.1").build();
            require(result.getClientCertFile()==null&&result.getClientCertData()==null&&result.getClientKeyFile()==null&&result.getClientKeyData()==null&&result.getUsername()==null&&result.getPassword()==null);
            return result;
        }catch(Exception e){throw new ControlFailure("RESTRICTED_CREDENTIAL_UNAVAILABLE");}
    }
    public KubernetesClient open(){
        KubernetesClient client=null;
        try{
            client=new KubernetesClientBuilder().withConfig(configuration()).withHttpClientFactory(new io.fabric8.kubernetes.client.okhttp.OkHttpClientFactory(){
                @Override protected void additionalConfig(okhttp3.OkHttpClient.Builder builder){builder.followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).proxy(java.net.Proxy.NO_PROXY);}
            }).build();
            var info=client.authentication().v1().selfSubjectReviews().create(new SelfSubjectReviewBuilder().build()).getStatus().getUserInfo();
            require(IDENTITY.equals(info.getUsername()));
            require(info.getGroups()!=null&&info.getGroups().stream().allMatch(Set.of("system:serviceaccounts","system:serviceaccounts:incident-demo","system:authenticated")::contains));
            // A credential accidentally bound to admin privileges is rejected before even reading a workload.
            for(String[] permission:new String[][]{{"*","*","*","incident-demo"},{"get","","secrets","incident-demo"},{"create","","namespaces",""},{"create","rbac.authorization.k8s.io","rolebindings","incident-demo"},{"get","","pods","default"}}){
                var review=new SelfSubjectAccessReviewBuilder().withNewSpec().withNewResourceAttributes().withVerb(permission[0]).withGroup(permission[1]).withResource(permission[2]).withNamespace(permission[3]).endResourceAttributes().endSpec().build();
                require(Boolean.FALSE.equals(client.authorization().v1().selfSubjectAccessReview().create(review).getStatus().getAllowed()));
            }
            return client;
        }catch(Exception e){if(client!=null)client.close();throw new ControlFailure("RESTRICTED_IDENTITY_VERIFICATION_FAILED");}
    }
    private static void require(boolean condition){if(!condition)throw new ControlFailure("RESTRICTED_CREDENTIAL_INVALID");}
    private static void privateFile(Path path)throws Exception{
        require(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(path));
        require(path.toRealPath().equals(path));
        require(Files.getOwner(path).getName().equals(System.getProperty("user.name")));
        require(Files.getPosixFilePermissions(path).stream().allMatch(Set.of(PosixFilePermission.OWNER_READ,PosixFilePermission.OWNER_WRITE)::contains));
    }
}
