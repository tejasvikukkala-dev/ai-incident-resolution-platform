package com.incidentresolution;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.alert.entity.Alert;
import com.incidentresolution.alert.repository.AlertRepository;
import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.messaging.event.AlertReceived;
import com.incidentresolution.messaging.event.DomainEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;

/** Opt-in: ./mvnw -Pintegration verify. Requires a working Docker runtime. */
@Testcontainers
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@ActiveProfiles("dev")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FoundationIT {
    @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("pgvector/pgvector:0.8.2-pg16-bookworm").asCompatibleSubstituteFor("postgres"));
    @Container static GenericContainer<?> redis = new GenericContainer<>("redis:7.2.5-alpine").withExposedPorts(6379);
    @Container static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("app.dev.username", () -> "integration-admin");
        registry.add("app.dev.password", () -> "integration-only");
    }

    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.ai.provider.AIProvider ai;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.ai.provider.EmbeddingProvider embedding;
    @org.junit.jupiter.api.BeforeEach void mockProviders() {
        org.mockito.Mockito.when(ai.provider()).thenReturn("MOCK");org.mockito.Mockito.when(ai.model()).thenReturn("test-model");
        org.mockito.Mockito.when(ai.analyzeIncident(org.mockito.ArgumentMatchers.any())).thenAnswer(call->{
            var context=(com.incidentresolution.ai.model.AiContext)call.getArgument(0);
            return new com.incidentresolution.ai.model.RcaResult("Capacity degradation","Insufficient consumer capacity",new java.math.BigDecimal("0.7"),
                List.of("incident:"+context.incidentId()),List.of(new com.incidentresolution.ai.model.RcaResult.Action(com.incidentresolution.remediation.entity.RemediationStep.ActionType.NO_ACTION,Map.of(),"Human review required")),"Review required","Supplied alerts suggest a capacity issue",List.of("Consumer metrics"),context.evidenceManifest().stream().map(m->new com.incidentresolution.ai.model.RcaResult.EvidenceAssessment(m.metric(),m.availability(),m.value(),m.interpretation())).toList());
        });
        org.mockito.Mockito.when(embedding.provider()).thenReturn("MOCK");org.mockito.Mockito.when(embedding.model()).thenReturn("mock-embedding");org.mockito.Mockito.when(embedding.dimensions()).thenReturn(768);
        org.mockito.Mockito.when(embedding.embed(org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.anyBoolean(),org.mockito.ArgumentMatchers.any())).thenAnswer(call->{float[] v=new float[768];v[0]=1;return v;});
        var runbook=mapper.createObjectNode();com.incidentresolution.ai.provider.OllamaAIProvider.RUNBOOK.forEach(f->runbook.put(f,"Simulated evidence only; human review required"));
        var postmortem=mapper.createObjectNode();com.incidentresolution.ai.provider.OllamaAIProvider.POSTMORTEM.forEach(f->postmortem.put(f,"Grounded in stored simulation evidence"));
        org.mockito.Mockito.when(ai.generateRunbook(org.mockito.ArgumentMatchers.any())).thenReturn(runbook);
        org.mockito.Mockito.when(ai.generatePostmortem(org.mockito.ArgumentMatchers.any())).thenReturn(postmortem);
    }
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;
    @Autowired AlertRepository alerts;
    @Autowired ObjectMapper mapper;
    @Autowired StringRedisTemplate redisTemplate;
    @Autowired KafkaTemplate<String, String> kafkaTemplate;
    @Autowired TestRestTemplate http;

    @Test void migrationAndEntityMappingAreConsistent() throws Exception {
        assertThat(flyway.info().pending()).isEmpty();
        var entity=alert("display-test",UUID.randomUUID().toString());entity.setHost("host-1");entity.setPod("pod-1");entity.setMetricName("lag");entity.setMetricValue(java.math.BigDecimal.TEN);
        var response=new com.incidentresolution.alert.mapper.AlertMapper().toResponse(entity);
        assertThat(response.host()).isEqualTo("host-1");assertThat(response.pod()).isEqualTo("pod-1");assertThat(response.metricName()).isEqualTo("lag");assertThat(response.metricValue()).isEqualTo(java.math.BigDecimal.TEN);
        assertThat(flyway.info().current().getVersion().toString()).isEqualTo("10");
        assertThat(jdbc.queryForObject("select count(*) from roles", Integer.class)).isEqualTo(5);
        String externalId = UUID.randomUUID().toString();
        Alert first = alert("source-a", externalId);
        first.setRawPayload(mapper.readTree("{\"value\":42}"));
        alerts.saveAndFlush(first);
        alerts.saveAndFlush(alert("source-b", externalId));
        assertThat(alerts.findById(first.getId()).orElseThrow().getRawPayload().get("value").asInt()).isEqualTo(42);
        assertThatThrownBy(() -> alerts.saveAndFlush(alert("source-a", externalId)))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test void redisRoundTrip() {
        String key = "foundation:smoke:" + UUID.randomUUID();
        try {
            redisTemplate.opsForValue().set(key, "ok", Duration.ofSeconds(30));
            assertThat(redisTemplate.opsForValue().get(key)).isEqualTo("ok");
        } finally { redisTemplate.delete(key); }
    }

    @Test void kafkaRoundTrip() throws Exception {
        var properties = Map.<String, Object>of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
            ConsumerConfig.GROUP_ID_CONFIG, "foundation-smoke-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        UUID id = UUID.randomUUID();
        var event = new DomainEvent<>(UUID.randomUUID(), 1, "AlertReceived", id, UUID.randomUUID(),
            OffsetDateTime.now(), new AlertReceived(id, "smoke"));
        kafkaTemplate.send(KafkaConfig.DOMAIN_EVENTS_TOPIC, id.toString(), mapper.writeValueAsString(event)).get(10, TimeUnit.SECONDS);
        try (var consumer = new KafkaConsumer<String, String>(properties, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(KafkaConfig.DOMAIN_EVENTS_TOPIC));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            boolean found = false;
            while (!found && System.nanoTime() < deadline) {
                for (var record : consumer.poll(Duration.ofSeconds(1))) {
                    if (id.toString().equals(record.key())) {
                        assertThat(mapper.readTree(record.value()).get("eventType").asText()).isEqualTo("AlertReceived");
                        found = true;
                    }
                }
            }
            assertThat(found).isTrue();
        }
    }

    @Test void groundingFailurePreventsReportPlanApprovalAndExecution() throws Exception {
        var alert=api("POST","/api/v1/alerts",input("grounding-failure-"+UUID.randomUUID(),UUID.randomUUID().toString()),201);
        UUID incident=incidentFor(alert.path("id").asText());
        org.mockito.Mockito.doThrow(new com.incidentresolution.ai.provider.AiUnavailableException("GROUNDING_FAILED")).when(ai).analyzeIncident(org.mockito.ArgumentMatchers.any());
        api("POST","/api/v1/incidents/"+incident+"/analysis",null,202);
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(()->assertThat(jdbc.queryForObject("select status from incidents where id=?",String.class,incident)).isEqualTo("FAILED"));
        assertThat(jdbc.queryForObject("select logs->>'cause' from analysis_jobs where incident_id=?",String.class,incident)).isEqualTo("GROUNDING_FAILED");
        assertThat(jdbc.queryForObject("select count(*) from rca_reports where incident_id=?",Integer.class,incident)).isZero();
        api("POST","/api/v1/incidents/"+incident+"/remediations",recommendation("MEDIUM"),409);
        assertThat(jdbc.queryForObject("select count(*) from remediation_plans where incident_id=?",Integer.class,incident)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from approval_requests where incident_id=?",Integer.class,incident)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from execution_records where incident_id=?",Integer.class,incident)).isZero();
    }

    @Autowired com.incidentresolution.ai.service.AiTelemetry groundingAudit;
    @Test void rawGroundingFailureIsPreservedAndPendingApprovalCannotBypassIt() throws Exception {
        var alert=api("POST","/api/v1/alerts",input("grounding-approval-"+UUID.randomUUID(),UUID.randomUUID().toString()),201);
        UUID incident=incidentFor(alert.path("id").asText());api("POST","/api/v1/incidents/"+incident+"/analysis",null,202);
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(()->assertThat(jdbc.queryForObject("select status from incidents where id=?",String.class,incident)).isEqualTo("ROOT_CAUSE_IDENTIFIED"));
        var plan=api("POST","/api/v1/incidents/"+incident+"/remediations",recommendation("MEDIUM"),201);
        String raw="{\"incidentSummary\":\"Memory evidence unavailable\"}";
        groundingAudit.grounding(incident,"test-model",1,"GROUNDING_FAILED","[]",raw,"[\"memory contradiction\"]");
        assertThat(jdbc.queryForObject("select raw_model_result from ai_grounding_attempts where incident_id=?",String.class,incident)).isEqualTo(raw);
        api("POST","/api/v1/approvals/"+plan.path("approvalId").asText()+"/approve",Map.of("comments","Must be blocked"),409);
        assertThat(jdbc.queryForObject("select status from approval_requests where id=?",String.class,UUID.fromString(plan.path("approvalId").asText()))).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select count(*) from execution_records where incident_id=?",Integer.class,incident)).isZero();
    }

    @Test void healthIncludesAllInfrastructure() {
        var publicHealth = http.getForEntity("/actuator/health", String.class);
        assertThat(publicHealth.getStatusCode().value()).isEqualTo(200);
        assertThat(publicHealth.getBody()).contains("UP").doesNotContain("components");
        var health = http.withBasicAuth("integration-admin", "integration-only")
            .getForEntity("/actuator/health", String.class);
        assertThat(health.getStatusCode().value()).isEqualTo(200);
        assertThat(health.getBody()).contains("db", "redis", "kafka");
    }

    private Alert alert(String source, String externalId) {
        Alert alert = new Alert();
        alert.setSource(source);
        alert.setExternalId(externalId);
        alert.setSeverity(Alert.Severity.INFO);
        alert.setDetectedAt(OffsetDateTime.now());
        return alert;
    }

    @org.springframework.boot.test.web.server.LocalServerPort int port;

    private final java.net.http.HttpClient apiClient=java.net.http.HttpClient.newBuilder()
        .cookieHandler(new java.net.CookieManager(null,java.net.CookiePolicy.ACCEPT_ALL)).build();
    private String csrfToken;

    private com.fasterxml.jackson.databind.JsonNode api(String method,String path,Object body,int expected) throws Exception {
        if (csrfToken==null || !method.equals("GET")) {
            var csrfRequest=java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:"+port+"/api/v1/csrf"))
                .header("Authorization","Basic "+java.util.Base64.getEncoder().encodeToString("integration-admin:integration-only".getBytes(java.nio.charset.StandardCharsets.UTF_8))).GET().build();
            var result=apiClient.send(csrfRequest,java.net.http.HttpResponse.BodyHandlers.ofString());
            assertThat(result.statusCode()).isEqualTo(200);csrfToken=mapper.readTree(result.body()).path("token").asText();
        }
        var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:"+port+path))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization","Basic "+java.util.Base64.getEncoder().encodeToString("integration-admin:integration-only".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            .header("Content-Type","application/json").header("X-CSRF-TOKEN",csrfToken)
            .method(method,body==null?java.net.http.HttpRequest.BodyPublishers.noBody():java.net.http.HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        var response=apiClient.send(request,java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).withFailMessage("%s %s: %s",method,path,response.body()).isEqualTo(expected);
        return mapper.readTree(response.body());
    }
    private Map<String,Object> input(String service,String externalId) {
        return Map.of("source","  MONITOR  ","externalId",externalId,"service",service,"environment"," DEV ",
            "severity","WARNING","message","Service timeout","detectedAt",OffsetDateTime.now().minusSeconds(2).toString(),
            "errorFamily","timeout","correlationKey","backend-timeout");
    }
    private UUID incidentFor(String alertId) {
        java.util.concurrent.atomic.AtomicReference<UUID> id=new java.util.concurrent.atomic.AtomicReference<>();
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var matches=jdbc.queryForList("select incident_id from incident_alerts where alert_id=?",UUID.class,UUID.fromString(alertId));
            assertThat(matches).hasSize(1);id.set(matches.get(0));
        });return id.get();
    }
    private Map<String,Object> recommendation(String risk) {
        return Map.of("title","Safe simulation","description","No infrastructure changes","riskLevel",risk,
            "expectedResult","Simulated recovery only","steps",List.of(Map.of("actionType","NO_ACTION","target","service",
            "parameters",Map.of(),"rollback",Map.of("actionType","NO_ACTION","parameters",Map.of()),"timeoutSeconds",30)));
    }
    private void awaitStatus(UUID id,String status) {
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(40)).untilAsserted(() ->
            assertThat(api("GET","/api/v1/incidents/"+id,null,200).path("status").asText()).isEqualTo(status));
    }

    @Test void completeIncidentLifecycleThroughRestAndKafka() throws Exception {
        String service="checkout-"+UUID.randomUUID();String external=UUID.randomUUID().toString();
        var first=api("POST","/api/v1/alerts",input(service,external),201);
        assertThat(first.path("source").asText()).isEqualTo("monitor");assertThat(first.path("environment").asText()).isEqualTo("dev");
        UUID id=incidentFor(first.path("id").asText());
        api("POST","/api/v1/alerts",input(service,external),409);
        var second=api("POST","/api/v1/alerts",input(service,UUID.randomUUID().toString()),201);
        assertThat(incidentFor(second.path("id").asText())).isEqualTo(id);
        var detail=api("GET","/api/v1/incidents/"+id,null,200);assertThat(detail.path("alerts")).hasSize(2);
        assertThat(api("GET","/api/v1/incidents/number/"+detail.path("incidentNumber").asText(),null,200).path("id").asText()).isEqualTo(id.toString());
        api("PATCH","/api/v1/incidents/"+id+"/status",Map.of("status","RESOLVED"),409);
        api("PATCH","/api/v1/incidents/"+id+"/status",Map.of("status","INVESTIGATING"),200);
        api("PATCH","/api/v1/incidents/"+id+"/assign",Map.of("team","platform-sre"),200);
        api("POST","/api/v1/incidents/"+id+"/analysis",null,202);awaitStatus(id,"ROOT_CAUSE_IDENTIFIED");
        var analysis=api("GET","/api/v1/incidents/"+id+"/analysis",null,200).get(0);
        assertThat(analysis.path("status").asText()).isEqualTo("SUCCEEDED");assertThat(analysis.path("report").path("provider").asText()).isEqualTo("MOCK");
        assertThat(analysis.path("context").path("incident").path("alerts")).hasSize(2);
        var plan=api("POST","/api/v1/incidents/"+id+"/remediations",recommendation("HIGH"),201);
        String approvalId=plan.path("approvalId").asText();assertThat(plan.path("requiresApproval").asBoolean()).isTrue();
        assertThat(api("GET","/api/v1/approvals/pending",null,200).toString()).contains(approvalId);
        api("PATCH","/api/v1/incidents/"+id+"/status",Map.of("status","REMEDIATING"),409);
        api("POST","/api/v1/approvals/"+approvalId+"/approve",Map.of("comments","Approved for dry run"),200);
        awaitStatus(id,"RESOLVED");
        api("POST","/api/v1/approvals/"+approvalId+"/approve",Map.of("comments","duplicate"),409);
        var execution=api("GET","/api/v1/incidents/"+id+"/executions",null,200);
        assertThat(execution).hasSize(1);assertThat(execution.get(0).path("status").asText()).isEqualTo("SUCCEEDED");
        assertThat(execution.get(0).path("verificationStatus").asText()).isEqualTo("PASSED");assertThat(execution.get(0).path("logs").path("simulated").asBoolean()).isTrue();
        assertThat(api("GET","/api/v1/incidents/"+id,null,200).path("timeline").toString()).contains("incident.created","alert.attached","analysis.completed","approval.requested","remediation.executed","verification.completed","incident.resolved");
        var audit=api("GET","/api/v1/audit?size=100&correlationId="+id,null,200);assertThat(audit.path("content").size()).isGreaterThanOrEqualTo(10);
        assertThat(audit.toString()).contains("integration-admin","system:dry-run-executor");
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
            assertThat(jdbc.queryForObject("select count(*) from incident_knowledge where incident_id=?",Integer.class,id)).isEqualTo(1));
        assertThat(api("GET","/api/v1/incidents/"+id+"/knowledge",null,200).path("simulated").asBoolean()).isTrue();
        var runbook=api("POST","/api/v1/incidents/"+id+"/runbooks",null,201);
        assertThat(runbook.path("status").asText()).isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("select count(*) from knowledge_embeddings where source_type='RUNBOOK' and source_id=?",Integer.class,UUID.fromString(runbook.path("id").asText()))).isZero();
        api("POST","/api/v1/runbooks/"+runbook.path("id").asText()+"/approve",null,200);
        api("POST","/api/v1/runbooks/"+runbook.path("id").asText()+"/approve",null,409);
        assertThat(api("POST","/api/v1/incidents/"+id+"/postmortem",null,201).path("content").has("executiveSummary")).isTrue();
        var rejectedBook=api("POST","/api/v1/incidents/"+id+"/runbooks",null,201);
        assertThat(api("POST","/api/v1/runbooks/"+rejectedBook.path("id").asText()+"/reject",Map.of("comments","Needs stronger evidence"),200).path("status").asText()).isEqualTo("REJECTED");
        api("POST","/api/v1/runbooks/"+rejectedBook.path("id").asText()+"/approve",null,409);
        assertThat(api("POST","/api/v1/assistant/query",Map.of("question","Why is this incident happening?","incidentId",id.toString()),200).path("mode").asText()).isEqualTo("RETRIEVAL_ONLY");

        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
            assertThat(jdbc.queryForObject("select count(*) from knowledge_embeddings where source_type='INCIDENT' and source_id=? and embedding is not null",Integer.class,id)).isEqualTo(1));
        api("POST","/api/v1/incidents/"+id+"/knowledge/reindex",null,202);
        assertThat(jdbc.queryForObject("select count(*) from knowledge_embeddings where source_type='INCIDENT' and source_id=? and embedding is not null",Integer.class,id)).isEqualTo(1);
        var related=api("POST","/api/v1/alerts",input("next-"+UUID.randomUUID(),UUID.randomUUID().toString()),201);UUID next=incidentFor(related.path("id").asText());
        assertThat(api("GET","/api/v1/incidents/"+next+"/similar",null,200).toString()).contains(id.toString());
        // Exact search must exclude incompatible dimensions and below-threshold candidates.
        jdbc.update("insert into knowledge_embeddings(source_type,source_id,incident_id,provider,model,dimensions,content_hash,searchable_text,embedding) values('INCIDENT',?,?,'MOCK','mock-embedding',2,?,'incompatible',cast('[1,0]' as vector))",id,id,"0".repeat(64));
        assertThat(api("GET","/api/v1/incidents/"+next+"/similar",null,200).toString()).contains(id.toString());
        float[] orthogonal=new float[768];orthogonal[1]=1;
        jdbc.update("update knowledge_embeddings set embedding=cast(? as vector) where incident_id=? and dimensions=768",com.incidentresolution.knowledge.service.EmbeddingStore.vector(orthogonal),id);
        assertThat(api("GET","/api/v1/incidents/"+next+"/similar",null,200).toString()).doesNotContain(id.toString());
        float[] matching=new float[768];matching[0]=1;
        jdbc.update("update knowledge_embeddings set embedding=cast(? as vector) where incident_id=? and dimensions=768",com.incidentresolution.knowledge.service.EmbeddingStore.vector(matching),id);
        api("POST","/api/v1/incidents/"+next+"/analysis",null,202);awaitStatus(next,"ROOT_CAUSE_IDENTIFIED");
        assertThat(api("GET","/api/v1/incidents/"+next+"/analysis",null,200).get(0).path("report").path("evidenceContext").path("historicalIncidentContext").toString()).contains(id.toString(),"approvedRunbooks");
        // Replays with new envelope IDs must not create a second execution or association.
        var replay=new DomainEvent<>(UUID.randomUUID(),1,"remediation.approved",id,id,OffsetDateTime.now(),
            new com.incidentresolution.messaging.event.Events.RemediationApproved(id,UUID.fromString(plan.path("id").asText()),UUID.fromString(approvalId)));
        kafkaTemplate.send(KafkaConfig.DOMAIN_EVENTS_TOPIC,id.toString(),mapper.writeValueAsString(replay)).get(10,TimeUnit.SECONDS);
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
            assertThat(jdbc.queryForObject("select count(*) from processed_events where event_id=? and consumer_name='execution-v1'",Integer.class,replay.eventId())).isEqualTo(1));
        assertThat(api("GET","/api/v1/incidents/"+id+"/executions",null,200)).hasSize(1);
        assertThatThrownBy(() -> jdbc.update("update audit_entries set action='tampered' where correlation_id=?",id)).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("delete from incident_timeline where incident_id=?",id)).isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test void rejectedLowRiskPlanCannotExecute() throws Exception {
        var alert=api("POST","/api/v1/alerts",input("reject-"+UUID.randomUUID(),UUID.randomUUID().toString()),201);
        UUID id=incidentFor(alert.path("id").asText());api("POST","/api/v1/incidents/"+id+"/analysis",null,202);awaitStatus(id,"ROOT_CAUSE_IDENTIFIED");
        var bad=mapper.valueToTree(recommendation("LOW"));((com.fasterxml.jackson.databind.node.ObjectNode)bad.path("steps").get(0)).put("actionType","SHELL");
        api("POST","/api/v1/incidents/"+id+"/remediations",bad,400);
        var plan=api("POST","/api/v1/incidents/"+id+"/remediations",recommendation("LOW"),201);
        String approvalId=plan.path("approvalId").asText();assertThat(plan.path("requiresApproval").asBoolean()).isTrue();
        api("POST","/api/v1/approvals/"+approvalId+"/reject",Map.of("comments","Revise recommendation"),200);
        awaitStatus(id,"ROOT_CAUSE_IDENTIFIED");api("POST","/api/v1/approvals/"+approvalId+"/approve",Map.of("comments","too late"),409);
        assertThat(api("GET","/api/v1/incidents/"+id+"/executions",null,200)).isEmpty();
        assertThat(api("GET","/api/v1/incidents/"+id+"/remediations",null,200).get(0).path("approvalStatus").asText()).isEqualTo("REJECTED");
    }

    @Test void malformedKafkaRecordGoesToDeadLetterTopic() throws Exception {
        String poison="not-json-"+UUID.randomUUID();
        kafkaTemplate.send(KafkaConfig.DOMAIN_EVENTS_TOPIC,"poison",poison).get(10,TimeUnit.SECONDS);
        var properties=Map.<String,Object>of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,kafka.getBootstrapServers(),ConsumerConfig.GROUP_ID_CONFIG,"dlt-"+UUID.randomUUID(),ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,"earliest");
        try(var consumer=new KafkaConsumer<String,String>(properties,new StringDeserializer(),new StringDeserializer())) {
            consumer.subscribe(List.of(KafkaConfig.DEAD_LETTER_TOPIC));
            org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(25)).until(() -> {
                for(var record:consumer.poll(Duration.ofSeconds(1))) if(record.value().equals(poison)) return true;
                return false;
            });
        }
    }

    @Test void aiUnavailableDoesNotLoseIncidentOrPoisonKafka() throws Exception {
        org.mockito.Mockito.doThrow(new com.incidentresolution.ai.provider.AiUnavailableException("AI_UNAVAILABLE")).when(ai).analyzeIncident(org.mockito.ArgumentMatchers.any());
        var alert=api("POST","/api/v1/alerts",input("failure-"+UUID.randomUUID(),UUID.randomUUID().toString()),201);
        UUID id=incidentFor(alert.path("id").asText());api("POST","/api/v1/incidents/"+id+"/analysis",null,202);awaitStatus(id,"FAILED");
        var failed=api("GET","/api/v1/incidents/"+id+"/analysis",null,200).get(0);
        assertThat(failed.path("status").asText()).isEqualTo("FAILED");assertThat(failed.path("diagnostics").path("retryable").asBoolean()).isTrue();
        assertThat(api("GET","/api/v1/incidents/"+id,null,200).path("alerts")).hasSize(1);
        api("PATCH","/api/v1/incidents/"+id+"/status",Map.of("status","INVESTIGATING"),200);
        assertThat(http.getForEntity("/actuator/health",String.class).getStatusCode().value()).isEqualTo(200);
    }

    @Test void operationsEndpointsAndAssistantValidateRequests() throws Exception {
        assertThat(api("GET","/api/v1/operations/dashboard",null,200).has("activeIncidents")).isTrue();
        assertThat(api("GET","/api/v1/operations/incidents?search=unlikely-missing-incident",null,200).path("content")).isEmpty();
        api("GET","/api/v1/operations/incidents?sort=invalid",null,400);
        api("GET","/api/v1/operations/approvals",null,200);
        api("GET","/api/v1/operations/runbooks",null,200);
        api("GET","/api/v1/operations/audit?from=invalid",null,400);
        api("GET","/api/v1/operations/audit",null,200);
        assertThat(api("GET","/api/v1/operations/health",null,200).path("verificationProvider").asText()).isEqualTo("simulated");
        api("POST","/api/v1/assistant/query",Map.of("question",""),400);
    }

    @Test void deploymentsDependenciesAndOperationalContext() throws Exception {
        String name="deploy-"+UUID.randomUUID();var service=api("POST","/api/v1/services",Map.of("name",name),200);var dependency=api("POST","/api/v1/services",Map.of("name",name+"-db"),200);
        var sid=service.path("id").asText();var target=dependency.path("id").asText();
        api("POST","/api/v1/deployments",Map.of("serviceId",sid,"version","v2","environment","dev","deployedAt",java.time.OffsetDateTime.now().minusMinutes(8).toString(),"commitSha","abc1234","pipelineId","build-5","status","SUCCEEDED"),201);
        api("POST","/api/v1/service-dependencies",Map.of("sourceServiceId",sid,"targetServiceId",target,"type","DATABASE"),201);
        api("POST","/api/v1/service-dependencies",Map.of("sourceServiceId",sid,"targetServiceId",target,"type","DATABASE"),409);
        api("POST","/api/v1/service-dependencies",Map.of("sourceServiceId",sid,"targetServiceId",sid,"type","HTTP"),400);
        assertThat(api("GET","/api/v1/services/"+sid+"/deployments",null,200)).hasSize(1);
        var alert=api("POST","/api/v1/alerts",input(name,UUID.randomUUID().toString()),201);UUID id=incidentFor(alert.path("id").asText());
        // input() uses dev environment; correlation must use only earlier deployments for that environment.
        var context=api("GET","/api/v1/incidents/"+id+"/operational-context",null,200);
        assertThat(context.path("dependencies")).hasSize(1);assertThat(context.path("monitoringStatus").asText()).isEqualTo("NOT_CONFIGURED");
        assertThat(context.path("recentDeploymentChanges")).hasSize(1);
        api("POST","/api/v1/incidents/"+id+"/analysis",null,202);awaitStatus(id,"ROOT_CAUSE_IDENTIFIED");
        var rca=api("GET","/api/v1/incidents/"+id+"/analysis",null,200).get(0).path("report").path("evidenceContext");
        assertThat(rca.toString()).contains("recentDeploymentChanges","operationalEvidence","v2");
    }

    @Test void docsAndNotFoundResponsesAreAvailable() throws Exception {
        api("GET","/api/v1/incidents/"+UUID.randomUUID(),null,404);
        assertThat(api("GET","/v3/api-docs",null,200).path("paths").has("/api/v1/alerts")).isTrue();
    }
    @Test void alertsWithoutExternalIdsDeduplicateAfterHostNormalization() throws Exception {
        var input=new java.util.HashMap<String,Object>(input("dedup-"+UUID.randomUUID(),"unused"));
        input.remove("externalId");input.put("host","  node-1  ");
        api("POST","/api/v1/alerts",input,201);
        input.put("host","node-1");
        api("POST","/api/v1/alerts",input,409);
    }
    @Test void boundedPerformanceBaselineOnIsolatedContainers() throws Exception {
        String service="perf-"+UUID.randomUUID();
        var timings=new java.util.LinkedHashMap<String,List<Double>>();
        for(String op:List.of("alert-ingestion","incident-retrieval","incident-search"))timings.put(op,new java.util.ArrayList<>());
        String alert=null;
        for(int n=0;n<5;n++) {
            long start=System.nanoTime();
            alert=api("POST","/api/v1/alerts",input(service,UUID.randomUUID().toString()),201).path("id").asText();
            timings.get("alert-ingestion").add((System.nanoTime()-start)/1e6);Thread.sleep(100);
        }
        UUID id=incidentFor(alert);
        for(int n=0;n<10;n++) {
            long start=System.nanoTime();api("GET","/api/v1/incidents/"+id,null,200);
            timings.get("incident-retrieval").add((System.nanoTime()-start)/1e6);
            start=System.nanoTime();api("GET","/api/v1/operations/incidents?search="+service,null,200);
            timings.get("incident-search").add((System.nanoTime()-start)/1e6);Thread.sleep(100);
        }
        var result=new java.util.LinkedHashMap<String,Object>();
        result.put("scope","Isolated Testcontainers, serial requests, includes HTTP/auth overhead; not a production capacity benchmark");
        result.put("recordedAt",java.time.Instant.now().toString());
        var summary=new java.util.LinkedHashMap<String,Object>();
        timings.forEach((name,values)->{var sorted=values.stream().sorted().toList();summary.put(name,Map.of("requests",values.size(),"meanMs",values.stream().mapToDouble(Double::doubleValue).average().orElseThrow(),"p95Ms",sorted.get((int)Math.ceil(sorted.size()*.95)-1)));});
        result.put("results",summary);java.nio.file.Files.writeString(java.nio.file.Path.of("target/phase7-performance.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result));
    }

}
