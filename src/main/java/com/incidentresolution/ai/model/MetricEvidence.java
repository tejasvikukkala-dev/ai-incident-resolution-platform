package com.incidentresolution.ai.model;
import java.math.BigDecimal;
/** Server-built observation, never inferred from alerts, history or model output. */
public record MetricEvidence(String metric, BigDecimal value, String unit, String windowStart,
    String windowEnd, String observedAt, String source, BigDecimal threshold, boolean availability,
    boolean required) {
    public String interpretation(){return !availability?"MISSING":value.compareTo(threshold)>0?"ABOVE_THRESHOLD":"WITHIN_THRESHOLD";}
}
