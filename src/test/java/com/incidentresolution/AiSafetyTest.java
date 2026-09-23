package com.incidentresolution;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.ai.service.*;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;
class AiSafetyTest {
    private final ObjectMapper json=new ObjectMapper();
    private final RcaValidator validator=new RcaValidator(json,new SafeActionPolicy());
    private final UUID id=UUID.randomUUID();
    private AiContext context(){return new AiContext(id,id,json.createObjectNode(),json.createArrayNode(),Map.of("alert:1","Current alert"));}
    private com.fasterxml.jackson.databind.node.ObjectNode valid() throws Exception {var result=(com.fasterxml.jackson.databind.node.ObjectNode)json.readTree("""
        {"incidentSummary":"Lag alert","probableRootCause":"Possible insufficient capacity","confidenceScore":0.7,
         "supportingEvidence":["alert:1"],"recommendedActions":[{"actionType":"SCALE_DEPLOYMENT","parameters":{"namespace":"dev","deployment":"consumer","replicas":"3"},"reason":"Capacity hypothesis"}],
         "riskAssessment":"Human approval required","reasoningSummary":"Lag is supplied evidence, capacity is a hypothesis","additionalDataRequired":["Consumer utilization"]}
        """);
        result.set("evidenceAssessment",json.valueToTree(context().evidenceManifest().stream().map(m->new RcaResult.EvidenceAssessment(m.metric(),m.availability(),m.value(),m.interpretation())).toList()));return result;}
    @Test void structuredRcaParsesSafeRecommendation() throws Exception {var r=validator.parse(valid().toString(),context());assertThat(r.confidenceLevel()).isEqualTo("MEDIUM");assertThat(r.recommendedActions().get(0).actionType().name()).isEqualTo("SCALE_DEPLOYMENT");}
    @ParameterizedTest @ValueSource(strings={"-0.1","1.1","NaN","null","\"0.7\""}) void invalidConfidenceRejected(String value) throws Exception {var n=valid();n.set("confidenceScore",value.equals("NaN")?json.getNodeFactory().textNode(value):json.readTree(value));assertThatThrownBy(()->validator.parse(n.toString(),context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void inventedEvidenceRejected() throws Exception {var n=valid();n.putArray("supportingEvidence").add("unavailable-log");assertThatThrownBy(()->validator.parse(n.toString(),context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void unsupportedActionRejected() throws Exception {var n=valid();((com.fasterxml.jackson.databind.node.ObjectNode)n.path("recommendedActions").get(0)).put("actionType","SHELL");assertThatThrownBy(()->validator.parse(n.toString(),context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void arbitraryCommandParameterRejected() throws Exception {var n=valid();((com.fasterxml.jackson.databind.node.ObjectNode)n.path("recommendedActions").get(0).path("parameters")).put("command","kubectl delete");assertThatThrownBy(()->validator.parse(n.toString(),context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void malformedJsonRejected(){assertThatThrownBy(()->validator.parse("not json",context())).isInstanceOf(IllegalArgumentException.class);}
    @Test void lowConfidenceRequiresAdditionalEvidence() throws Exception {var n=valid();n.put("confidenceScore",0.2);n.putArray("additionalDataRequired");assertThatThrownBy(()->validator.parse(n.toString(),context())).isInstanceOf(IllegalArgumentException.class);}
    @ParameterizedTest @ValueSource(strings={"0.49","0.50","0.79","0.80","1.0"}) void confidenceBands(String value) throws Exception {var n=valid();n.put("confidenceScore",new java.math.BigDecimal(value));var result=validator.parse(n.toString(),context());double v=Double.parseDouble(value);assertThat(result.confidenceLevel()).isEqualTo(v>=.8?"HIGH":v>=.5?"MEDIUM":"LOW");}
    @Test void redactsCredentialsAndBoundsData(){var clean=new EvidenceSanitizer(json).clean(Map.of("password","secret","metadata",Map.of("apiKey","hide","service","consumer")));assertThat(clean.toString()).doesNotContain("secret","hide").contains("consumer");}
    @Test void historicalTargetsCannotBeProposedAsCurrentTargets() throws Exception {
        var current=json.createObjectNode();current.putObject("operationalContext").put("monitoringStatus","QUERIED");current.putObject("incident").put("service","payments");
        var grounded=new AiContext(id,id,current,json.createObjectNode().put("historicalTarget","consumer"),Map.of("alert:1","Current alert"));
        assertThatThrownBy(()->validator.parse(valid().toString(),grounded)).isInstanceOf(IllegalArgumentException.class);
    }
}
