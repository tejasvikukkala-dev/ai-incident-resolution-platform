package com.incidentresolution.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.*;
import java.time.Duration;

@Component @Validated @ConfigurationProperties("app.ai")
public class AiProperties {
    @NotBlank private String provider="ollama";
    @NotBlank private String model;
    @NotBlank private String embeddingModel;
    @NotBlank private String baseUrl="http://127.0.0.1:11434";
    @Min(1) @Max(4096) private int dimensions=768;
    @Min(1) @Max(10) private int topK=3;
    @DecimalMin("0") @DecimalMax("1") private double similarityThreshold=0.65;
    private Duration timeout=Duration.ofSeconds(90);
    @Min(1) @Max(3) private int attempts=2;
    public String getProvider(){return provider;} public void setProvider(String v){provider=v;}
    public String getModel(){return model;} public void setModel(String v){model=v;}
    public String getEmbeddingModel(){return embeddingModel;} public void setEmbeddingModel(String v){embeddingModel=v;}
    public String getBaseUrl(){return baseUrl;} public void setBaseUrl(String v){baseUrl=v;}
    public int getDimensions(){return dimensions;} public void setDimensions(int v){dimensions=v;}
    public int getTopK(){return topK;} public void setTopK(int v){topK=v;}
    public double getSimilarityThreshold(){return similarityThreshold;} public void setSimilarityThreshold(double v){similarityThreshold=v;}
    public Duration getTimeout(){return timeout;} public void setTimeout(Duration v){timeout=v;}
    public int getAttempts(){return attempts;} public void setAttempts(int v){attempts=v;}
}
