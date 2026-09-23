package com.incidentresolution;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.service.*;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;
/** Opt-in only: LIVE_AI_TEST=true ./mvnw -Dtest=LiveAiTest test */
@EnabledIfEnvironmentVariable(named="LIVE_AI_TEST",matches="true")
class LiveAiTest {
    @Test void localRcaAndEmbeddings() {
        var json=new ObjectMapper();var config=new AiProperties();config.setModel(System.getenv().getOrDefault("AI_MODEL","qwen3:4b-instruct"));config.setEmbeddingModel(System.getenv().getOrDefault("EMBEDDING_MODEL","nomic-embed-text:v1.5"));config.setBaseUrl(System.getenv().getOrDefault("OLLAMA_BASE_URL","http://127.0.0.1:11434"));
        var client=new OllamaClient(config,json,mock(AiTelemetry.class));AIProvider ai=new OllamaAIProvider(client,config,json,new RcaValidator(json,new SafeActionPolicy()));
        UUID id=UUID.randomUUID();var current=json.createObjectNode().put("alert","Kafka consumer lag increasing, consumers saturated; namespace dev, deployment orders-consumer, replicas 1, 6 partitions. Proposed scale to 3 requires human review.");
        var context=new AiContext(id,id,current,json.createArrayNode(),Map.of("incident:"+id,"Current supplied monitoring alert"));
        var rca=ai.analyzeIncident(context);assertThat(rca.probableRootCause()).isNotBlank();assertThat(rca.confidenceScore()).isBetween(java.math.BigDecimal.ZERO,java.math.BigDecimal.ONE);
        assertThat(new OllamaEmbeddingProvider(client,config).embed("Kafka consumer lag",true,id)).hasSize(768);
    }
}
