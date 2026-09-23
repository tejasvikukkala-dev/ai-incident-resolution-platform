package com.incidentresolution.analysis.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "rca_reports")
public class RcaReport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "incident_id", nullable = false)
    private UUID incidentId;

    public UUID getIncidentId() { return incidentId; }
    public void setIncidentId(UUID incidentId) { this.incidentId = incidentId; }

    @Column(name = "analysis_job_id")
    private UUID analysisJobId;

    public UUID getAnalysisJobId() { return analysisJobId; }
    public void setAnalysisJobId(UUID analysisJobId) { this.analysisJobId = analysisJobId; }

    @Column(name = "summary", columnDefinition = "text")
    private String summary;

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    @Column(name = "probable_root_cause", columnDefinition = "text")
    private String probableRootCause;

    public String getProbableRootCause() { return probableRootCause; }
    public void setProbableRootCause(String probableRootCause) { this.probableRootCause = probableRootCause; }

    @Column(name = "confidence_score", precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    public BigDecimal getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(BigDecimal confidenceScore) { this.confidenceScore = confidenceScore; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supporting_evidence", columnDefinition = "jsonb")
    private JsonNode supportingEvidence;

    public JsonNode getSupportingEvidence() { return supportingEvidence; }
    public void setSupportingEvidence(JsonNode supportingEvidence) { this.supportingEvidence = supportingEvidence; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "recommended_actions", columnDefinition = "jsonb")
    private JsonNode recommendedActions;

    public JsonNode getRecommendedActions() { return recommendedActions; }
    public void setRecommendedActions(JsonNode recommendedActions) { this.recommendedActions = recommendedActions; }

    @Column(name = "ai_provider", length = 200)
    private String aiProvider;

    public String getAiProvider() { return aiProvider; }
    public void setAiProvider(String aiProvider) { this.aiProvider = aiProvider; }

    @Column(name = "ai_model", length = 200)
    private String aiModel;

    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }

    @Column(name = "generated_at", nullable = false)
    private OffsetDateTime generatedAt = OffsetDateTime.now();

    public OffsetDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(OffsetDateTime generatedAt) { this.generatedAt = generatedAt; }

    @Column(name = "created_by")
    private UUID createdBy;

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name="structured_result", columnDefinition="jsonb")
    private JsonNode structuredResult;
    public JsonNode getStructuredResult(){return structuredResult;}
    public void setStructuredResult(JsonNode v){structuredResult=v;}
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name="evidence_context", columnDefinition="jsonb")
    private JsonNode evidenceContext;
    public JsonNode getEvidenceContext(){return evidenceContext;}
    public void setEvidenceContext(JsonNode v){evidenceContext=v;}

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

}
