package com.incidentresolution.observability;
import java.time.Instant;import java.util.List;
public interface OperationalEvidenceProvider {
 record Evidence(String metric,Double value,String unit,Instant windowStart,Instant windowEnd,Instant observedAt,String source,double threshold,String status,int samples,String explanation){}
 List<Evidence> collect(String service,String environment,Instant start,Instant end);
}
