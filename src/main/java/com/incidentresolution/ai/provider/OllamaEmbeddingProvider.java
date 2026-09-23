package com.incidentresolution.ai.provider;
import com.incidentresolution.ai.config.AiProperties;
import java.util.*;
import org.springframework.stereotype.Component;
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.ai.embedding-provider",havingValue="ollama",matchIfMissing=true)
public class OllamaEmbeddingProvider implements EmbeddingProvider {
    private final OllamaClient client;private final AiProperties config;
    public OllamaEmbeddingProvider(OllamaClient client,AiProperties config){this.client=client;this.config=config;}
    public String provider(){return "ollama";} public String model(){return config.getEmbeddingModel();} public int dimensions(){return config.getDimensions();}
    public float[] embed(String text,boolean query,UUID incident) {
        // Nomic v1.5 requires task prefixes; adapter-specific, never part of business logic.
        String input=(query?"search_query: ":"search_document: ")+text;
        return client.call("/api/embed",model(),"embedding",incident,Map.of("model",model(),"input",input,"truncate",false),node -> {
            var vector=node.path("embeddings").path(0);if(!vector.isArray() || vector.size()!=dimensions())throw new IllegalArgumentException("Embedding dimensions mismatch");
            float[] values=new float[dimensions()];double norm=0;
            for(int i=0;i<values.length;i++){if(!vector.get(i).isNumber())throw new IllegalArgumentException("Invalid embedding");values[i]=vector.get(i).floatValue();if(!Float.isFinite(values[i]))throw new IllegalArgumentException("Non-finite embedding");norm+=values[i]*values[i];}
            if(norm==0)throw new IllegalArgumentException("Zero embedding");return values;
        });
    }
}
