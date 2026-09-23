package com.incidentresolution;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.service.*;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class OllamaProviderTest {
    private final ObjectMapper json=new ObjectMapper();
    private final OllamaClient client=mock(OllamaClient.class);
    private AiProperties config(){var c=new AiProperties();c.setModel("test-chat");c.setEmbeddingModel("test-embed");c.setDimensions(3);return c;}
    private AiContext context(){UUID id=UUID.randomUUID();return new AiContext(id,id,json.createObjectNode().put("evidence","CURRENT"),json.createObjectNode().put("history","HISTORICAL"),Map.of("incident:"+id,"Supplied incident"));}
    @SuppressWarnings("unchecked") private void respond(JsonNode wire){when(client.call(anyString(),anyString(),anyString(),any(),anyMap(),any())).thenAnswer(call->((Function<JsonNode,Object>)call.getArgument(5)).apply(wire));}
    @Test void embeddingGeneratedAndDimensionChecked() throws Exception {respond(json.readTree("{\"embeddings\":[[1,0,0]]}"));EmbeddingProvider p=new OllamaEmbeddingProvider(client,config());assertThat(p.embed("lag",true,UUID.randomUUID())).containsExactly(1,0,0);}
    @Test void mismatchedEmbeddingRejected() throws Exception {respond(json.readTree("{\"embeddings\":[[1,0]]}"));assertThatThrownBy(()->new OllamaEmbeddingProvider(client,config()).embed("lag",true,UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);}
    @Test void zeroEmbeddingRejected() throws Exception {respond(json.readTree("{\"embeddings\":[[0,0,0]]}"));assertThatThrownBy(()->new OllamaEmbeddingProvider(client,config()).embed("lag",true,UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);}
    @Test void runbookUsesProviderBoundaryAndValidatesSections(){var fields=json.createObjectNode();OllamaAIProvider.RUNBOOK.forEach(f->fields.put(f,"Supplied facts only"));respond(json.createObjectNode().put("done",true).set("message",json.createObjectNode().put("content",fields.toString())));AIProvider ai=new OllamaAIProvider(client,config(),json,new RcaValidator(json,new SafeActionPolicy()));assertThat(ai.generateRunbook(context()).size()).isEqualTo(10);}
    @Test void postmortemUsesProviderBoundaryAndValidatesSections(){var fields=json.createObjectNode();OllamaAIProvider.POSTMORTEM.forEach(f->fields.put(f,"Supplied facts only"));respond(json.createObjectNode().put("done",true).set("message",json.createObjectNode().put("content",fields.toString())));AIProvider ai=new OllamaAIProvider(client,config(),json,new RcaValidator(json,new SafeActionPolicy()));assertThat(ai.generatePostmortem(context()).size()).isEqualTo(11);}
    @Test void missingRunbookSectionsRejected(){respond(json.createObjectNode().put("done",true).set("message",json.createObjectNode().put("content","{}")));assertThatThrownBy(()->new OllamaAIProvider(client,config(),json,new RcaValidator(json,new SafeActionPolicy())).generateRunbook(context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void unavailableOllamaRetriesBoundedlyAndRecordsOnlyMetadata(){var c=config();c.setBaseUrl("http://127.0.0.1:1");c.setTimeout(java.time.Duration.ofMillis(100));var telemetry=mock(AiTelemetry.class);var transport=new OllamaClient(c,json,telemetry);
        assertThatThrownBy(()->transport.call("/api/chat","test-chat","analysis",UUID.randomUUID(),Map.of(),node->node)).isInstanceOf(AiUnavailableException.class);
        verify(telemetry,times(1)).record(any(),eq("ollama"),eq("test-chat"),eq("analysis"),any(),eq(false),eq("AI_UNAVAILABLE"),isNull(),isNull());
    }
    @Test @SuppressWarnings("unchecked") void monitoredSchemaOnlyAllowsCurrentStructuredTargets() {
        UUID id=UUID.randomUUID();var current=json.createObjectNode();current.putObject("incident").putObject("service").put("name","current-service");current.putObject("operationalContext").put("monitoringStatus","QUERIED");
        var ctx=new AiContext(id,id,current,json.createObjectNode().put("consumer","historical-consumer"),Map.of("incident:"+id,"Supplied incident"));
        when(client.call(anyString(),anyString(),anyString(),any(),anyMap(),any())).thenAnswer(call->{
            Map<String,Object> body=call.getArgument(4);JsonNode schema=json.valueToTree(body.get("format"));var variants=schema.path("properties").path("recommendedActions").path("items").path("anyOf");
            assertThat(variants.size()).isEqualTo(2);assertThat(variants.toString()).contains("current-service","NO_ACTION","RESTART_SERVICE").doesNotContain("historical-consumer","RESTART_CONSUMER");
            assertThat(body.get("messages").toString()).doesNotContain("JSON schema:");
            var result=json.createObjectNode();for(String field:List.of("incidentSummary","probableRootCause","riskAssessment","reasoningSummary"))result.put(field,"Insufficient causal evidence");result.put("confidenceScore",0.3);result.putArray("supportingEvidence").add("incident:"+id);result.putArray("additionalDataRequired").add("Service logs");result.set("evidenceAssessment",json.valueToTree(ctx.evidenceManifest().stream().map(m->new RcaResult.EvidenceAssessment(m.metric(),m.availability(),m.value(),m.interpretation())).toList()));var action=result.putArray("recommendedActions").addObject();action.put("actionType","NO_ACTION");action.putObject("parameters");action.put("reason","Collect diagnostic evidence");
            return ((Function<JsonNode,Object>)call.getArgument(5)).apply(json.createObjectNode().put("done",true).set("message",json.createObjectNode().put("content",result.toString())));
        });
        assertThat(new OllamaAIProvider(client,config(),json,new RcaValidator(json,new SafeActionPolicy())).analyzeIncident(ctx).confidenceScore()).isEqualByComparingTo("0.3");
    }

}
