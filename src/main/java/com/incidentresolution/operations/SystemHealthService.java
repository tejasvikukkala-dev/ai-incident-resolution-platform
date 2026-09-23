package com.incidentresolution.operations;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.remediationexecution.service.VerificationProperties;
import com.incidentresolution.common.health.KafkaHealthIndicator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.*;import java.net.http.*;import java.time.*;import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
@Service
public class SystemHealthService {
    @org.springframework.beans.factory.annotation.Value("${app.observability.grafana-url:http://127.0.0.1:3000}") private String grafanaUrl;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediationexecution.control.ControlledRemediationService remediation;
    private final JdbcTemplate jdbc;private final StringRedisTemplate redis;private final KafkaHealthIndicator kafka;private final AiProperties ai;private final VerificationProperties verification;private final ObjectMapper json;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    public SystemHealthService(JdbcTemplate jdbc,StringRedisTemplate redis,KafkaHealthIndicator kafka,AiProperties ai,VerificationProperties verification,ObjectMapper json){this.jdbc=jdbc;this.redis=redis;this.kafka=kafka;this.ai=ai;this.verification=verification;this.json=json;}
    public Map<String,Object> status(){Map<String,Object> m=new LinkedHashMap<>();m.put("springBoot","UP");
        try{jdbc.queryForObject("select 1",Integer.class);m.put("postgresql","UP");}catch(Exception e){m.put("postgresql","DOWN");}
        try{String pong=redis.execute((org.springframework.data.redis.core.RedisCallback<String>)c->c.ping());m.put("redis","PONG".equals(pong)?"UP":"DOWN");}catch(Exception e){m.put("redis","DOWN");}
        m.put("kafka",kafka.health().getStatus().getCode());m.put("aiModel",ai.getModel());m.put("embeddingModel",ai.getEmbeddingModel());m.put("verificationProvider",verification.getProvider());m.put("executionMode",remediation!=null&&remediation.configuredReal()?"REAL_KUBERNETES_EXECUTION":"SIMULATED");if(remediation!=null)m.put("remediationControl",remediation.status());
        try{var r=http.send(HttpRequest.newBuilder(URI.create(ai.getBaseUrl()+"/api/tags")).timeout(Duration.ofSeconds(2)).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)throw new IllegalStateException();Set<String> names=new HashSet<>();json.readTree(r.body()).path("models").forEach(n->names.add(n.path("name").asText()));m.put("ollama","UP");m.put("aiModelAvailable",names.contains(ai.getModel()));m.put("embeddingModelAvailable",names.contains(ai.getEmbeddingModel()));}catch(Exception e){m.put("ollama","DOWN");m.put("aiModelAvailable",false);m.put("embeddingModelAvailable",false);}
        m.put("prometheus",remote(verification.getBaseUrl()+"/-/ready",false));m.put("grafana",remote(grafanaUrl+"/api/health",true));
        if("UP".equals(m.get("prometheus"))){try{var r=http.send(HttpRequest.newBuilder(URI.create(verification.getBaseUrl()+"/api/v1/targets")).timeout(Duration.ofSeconds(2)).GET().build(),HttpResponse.BodyHandlers.ofString());var targets=json.readTree(r.body()).path("data").path("activeTargets");boolean platformUp=false;for(var target:targets)if(target.path("labels").path("job").asText().equals("incident-platform"))platformUp=target.path("health").asText().equals("up");if(!platformUp)m.put("prometheus","DEGRADED");}catch(Exception e){m.put("prometheus","DEGRADED");}}
        try{var u=URI.create(grafanaUrl);if(Set.of("http","https").contains(u.getScheme())&&Set.of("localhost","127.0.0.1").contains(u.getHost())&&u.getUserInfo()==null)m.put("grafanaUrl",grafanaUrl);}catch(Exception ignored){}
        if("UP".equals(m.get("ollama"))&&(!Boolean.TRUE.equals(m.get("aiModelAvailable"))||!Boolean.TRUE.equals(m.get("embeddingModelAvailable"))))m.put("ollama","DEGRADED");
        m.put("overall",m.containsValue("DOWN")||m.containsValue("DEGRADED")?"DEGRADED":"UP");m.put("checkedAt",Instant.now().toString());return m;
    }
    private String remote(String url,boolean grafana){if(url==null||url.isBlank())return "UNKNOWN";try{var r=http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(2)).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)return "DOWN";return grafana&&!"ok".equals(json.readTree(r.body()).path("database").asText())?"DEGRADED":"UP";}catch(InterruptedException e){Thread.currentThread().interrupt();return "UNKNOWN";}catch(Exception e){return "DOWN";}}
}
