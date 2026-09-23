package com.incidentresolution.ai.provider;
import java.util.UUID;
public interface EmbeddingProvider {
    String provider();
    String model();
    int dimensions();
    float[] embed(String text, boolean query, UUID incidentId);
}
