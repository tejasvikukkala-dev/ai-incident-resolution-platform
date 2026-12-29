package com.incidentresolution;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.ai.service.*;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class EvidenceGroundingTest {
 final ObjectMapper json=new ObjectMapper();final RcaValidator validator=new RcaValidator(json,new SafeActionPolicy());
 AiContext context(){
  var current=json.createObjectNode();var op=current.putObject("operationalContext");op.put("monitoringStatus","QUERIED");var metrics=op.putArray("operationalEvidence");
  for(String metric:List.of("cpu","memory","latency","http-error-rate")){
   var n=metrics.addObject();n.put("metric",metric);n.put("value",0.1);n.put("threshold",0.5);n.put("unit",metric.equals("latency")?"seconds":"ratio");n.put("source","prometheus");n.put("status","HEALTHY");n.put("windowStart","2026-09-17T12:00:00Z");n.put("windowEnd","2026-09-17T12:00:30Z");n.put("observedAt","2026-09-17T12:00:31Z");
  }
  UUID id=UUID.randomUUID();return new AiContext(id,id,current,json.createObjectNode().put("history","Memory was missing; CPU 99 in an unrelated historical incident"),Map.of("alert:1","Current alert"));
 }
 ObjectNode result(AiContext c){
  var n=json.createObjectNode();n.put("incidentSummary","Current observations within thresholds");n.put("probableRootCause","Undetermined");n.put("confidenceScore",0.3);n.putArray("supportingEvidence").add("alert:1");n.put("riskAssessment","LOW");n.put("reasoningSummary","No causal evidence");n.putArray("additionalDataRequired").add("Application diagnostic logs");
  var action=n.putArray("recommendedActions").addObject();action.put("actionType","NO_ACTION");action.putObject("parameters");action.put("reason","Collect causal evidence");
  n.set("evidenceAssessment",json.valueToTree(c.evidenceManifest().stream().map(m->new RcaResult.EvidenceAssessment(m.metric(),m.availability(),m.value(),m.interpretation())).toList()));return n;
 }
 ObjectNode assessment(ObjectNode n,String name){for(var a:n.path("evidenceAssessment"))if(a.path("metric").asText().equals(name))return (ObjectNode)a;throw new AssertionError();}
 @ParameterizedTest @ValueSource(strings={"memory","cpu","latency","http-error-rate"}) void suppliedMetricRecognized(String metric){var c=context();var r=validator.parse(result(c).toString(),c);assertThat(r.evidenceAssessment()).anySatisfy(a->{assertThat(a.metric()).isEqualTo(metric);assertThat(a.supplied()).isTrue();assertThat(a.observedValue()).isEqualByComparingTo("0.1");});}
 @Test void genuinelyMissingMetricReportedMissing(){var c=context();var m=(ObjectNode)c.currentIncidentEvidence().path("operationalContext").path("operationalEvidence").get(1);m.putNull("value");m.put("status","INSUFFICIENT_DATA");assertThat(validator.parse(result(c).toString(),c).evidenceAssessment()).anySatisfy(a->{assertThat(a.metric()).isEqualTo("memory");assertThat(a.supplied()).isFalse();assertThat(a.observedValue()).isNull();assertThat(a.interpretation()).isEqualTo("MISSING");});}
 @Test void hallucinatedMissingEvidenceRejected(){var c=context();var r=result(c);r.put("incidentSummary","Memory and Kafka lag data unavailable.");assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class).hasMessage("GROUNDING_FAILED");}
 @ParameterizedTest @ValueSource(strings={"No memory measurements were supplied","Current operational evidence is unavailable"}) void explicitAbsenceClaimsRejected(String prose){var c=context();var r=result(c).put("incidentSummary",prose);assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void falseSuppliedFlagRejected(){var c=context();var r=result(c);assessment(r,"memory").put("supplied",false);assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void conflictingValueRejected(){var c=context();var r=result(c);assessment(r,"cpu").put("observedValue",99);assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void conflictingInterpretationRejected(){var c=context();var r=result(c);assessment(r,"latency").put("interpretation","ABOVE_THRESHOLD");assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void duplicateOrOmittedAssessmentRejected(){var c=context();var r=result(c);((ArrayNode)r.path("evidenceAssessment")).remove(0);assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void conflictingManifestRejectedBeforeModel(){var c=context();var a=(ArrayNode)c.currentIncidentEvidence().path("operationalContext").path("operationalEvidence");a.add(a.get(0).deepCopy());assertThatThrownBy(c::evidenceManifest).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void unitsChecked(){var c=context();((ObjectNode)c.currentIncidentEvidence().path("operationalContext").path("operationalEvidence").get(2)).put("unit","milliseconds");assertThatThrownBy(c::evidenceManifest).isInstanceOf(RcaValidator.GroundingException.class);}
 @Test void ragCannotOverrideCurrentEvidence(){var c=context();var r=result(c);assertThat(validator.parse(r.toString(),c).evidenceAssessment()).allSatisfy(a->assertThat(a.observedValue()).isEqualByComparingTo("0.1"));r.put("reasoningSummary","Memory evidence is missing according to historical context");assertThatThrownBy(()->validator.parse(r.toString(),c)).isInstanceOf(RcaValidator.GroundingException.class);}
 @SuppressWarnings("unchecked") OllamaAIProvider provider(OllamaClient client,AiContext c,List<ObjectNode> results){
  var index=new java.util.concurrent.atomic.AtomicInteger();when(client.call(anyString(),anyString(),anyString(),any(),anyMap(),any())).thenAnswer(call->{
   Map<String,Object> body=call.getArgument(4);String prompt=body.get("messages").toString();assertThat(prompt.indexOf("CURRENT EVIDENCE MANIFEST")).isLessThan(prompt.indexOf("HISTORICAL INCIDENT CONTEXT:"));
   int i=index.getAndIncrement();if(i==1)assertThat(prompt).contains("CORRECTIVE GROUNDING RETRY","memory");
   return ((Function<JsonNode,Object>)call.getArgument(5)).apply(json.createObjectNode().put("done",true).set("message",json.createObjectNode().put("content",results.get(i).toString())));
  });var cfg=new AiProperties();cfg.setModel("test");return new OllamaAIProvider(client,cfg,json,validator);
 }
 @Test void correctiveRetryOncePreservesFailedRawThenAcceptsGrounded(){var c=context();var bad=result(c).put("incidentSummary","Memory evidence unavailable");var client=mock(OllamaClient.class);var r=provider(client,c,List.of(bad,result(c))).analyzeIncident(c);assertThat(r.confidenceScore()).isEqualByComparingTo("0.3");verify(client).grounding(eq(c.incidentId()),eq("test"),eq(1),eq("GROUNDING_FAILED"),any(),eq(bad.toString()),any());verify(client).grounding(eq(c.incidentId()),eq("test"),eq(2),eq("GROUNDED"),any(),anyString(),any());verify(client,times(2)).call(anyString(),anyString(),anyString(),any(),anyMap(),any());}
 @Test void secondInconsistencyFailsSafelyWithoutThirdCall(){var c=context();var bad=result(c).put("incidentSummary","Memory evidence unavailable");var client=mock(OllamaClient.class);assertThatThrownBy(()->provider(client,c,List.of(bad,bad)).analyzeIncident(c)).isInstanceOf(AiUnavailableException.class).hasMessageContaining("GROUNDING_FAILED");verify(client,times(2)).call(anyString(),anyString(),anyString(),any(),anyMap(),any());verify(client,times(2)).grounding(any(),anyString(),anyInt(),eq("GROUNDING_FAILED"),any(),eq(bad.toString()),any());}
 @Test void correctionCannotRaiseConfidence(){var c=context();var bad=result(c).put("incidentSummary","Memory evidence unavailable");var client=mock(OllamaClient.class);assertThatThrownBy(()->provider(client,c,List.of(bad,result(c).put("confidenceScore",0.8))).analyzeIncident(c)).isInstanceOf(AiUnavailableException.class).hasMessageContaining("GROUNDING_FAILED");}
 @Test void failedGroundingBlocksRemediationGate(){var jdbc=mock(org.springframework.jdbc.core.JdbcTemplate.class);UUID id=UUID.randomUUID();when(jdbc.queryForList(anyString(),eq(String.class),eq(id))).thenReturn(List.of("GROUNDING_FAILED"));assertThatThrownBy(()->new GroundingGate(jdbc).require(id)).isInstanceOf(com.incidentresolution.common.error.DomainException.class).hasMessageContaining("GROUNDING_FAILED");}

    @ParameterizedTest
    @ValueSource(strings = {"history:1", "alert:1,alert:1", "history:1,alert:1"})
    void checksCurrentAndDistinctReferences(String references) {
        var original = context();
        var c = new AiContext(original.incidentId(), original.correlationId(),
            original.currentIncidentEvidence(), original.historicalIncidentContext(),
            Map.of("alert:1", "Current alert", "history:1", "Past incident"));
        var response = result(c);
        response.set("supportingEvidence", json.valueToTree(references.split(",")));
        if (references.equals("history:1,alert:1")) {
            assertThatCode(() -> validator.parse(response.toString(), c)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> validator.parse(response.toString(), c))
                .isInstanceOf(RcaValidator.GroundingException.class);
        }
    }

    @Test
    void rejectsAmbiguousJson() {
        var c = context();
        String valid = result(c).toString();
        for (String invalid : List.of(valid + " {}", "{\"confidenceScore\":0.9," + valid.substring(1))) {
            assertThatThrownBy(() -> validator.parse(invalid, c))
                .isInstanceOf(RcaValidator.InvalidRcaException.class);
        }
    }
}
