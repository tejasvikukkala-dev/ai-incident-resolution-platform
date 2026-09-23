package com.incidentresolution.remediationexecution.service;
import com.fasterxml.jackson.databind.*;
import com.incidentresolution.incident.service.IncidentService;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
@Component @ConditionalOnProperty(name="app.verification.provider",havingValue="prometheus")
public class PrometheusVerificationProvider implements VerificationProvider {
    private final VerificationProperties config;private final IncidentService incidents;private final ObjectMapper json;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    public PrometheusVerificationProvider(VerificationProperties config,IncidentService incidents,ObjectMapper json){this.config=config;this.incidents=incidents;this.json=json;
        if(config.getChecks().isEmpty() || config.getChecks().size()>6)throw new IllegalArgumentException("Configure 1 to 6 verification checks");
        var uri=URI.create(config.getBaseUrl());if(!Set.of("http","https").contains(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)throw new IllegalArgumentException("Invalid Prometheus URL");
        config.getChecks().values().forEach(c->{if(!c.getQuery().contains("{service}")||!c.getQuery().contains("{environment}")||!Double.isFinite(c.getThreshold()))throw new IllegalArgumentException("Checks must be scoped to service and environment with finite thresholds");});
    }
    @org.springframework.beans.factory.annotation.Autowired(required=false) private com.incidentresolution.remediationexecution.repository.ExecutionRecordRepository records;
    public Result verify(UUID incidentId,UUID executionId) {
        var i=incidents.findById(incidentId);Instant beforeEnd=records==null?Instant.now().minusSeconds(config.getWindowSeconds()):records.findById(executionId).orElseThrow().getStartedAt().toInstant();
        Instant afterEnd=records==null?Instant.now():beforeEnd.plusSeconds(config.getSettlingSeconds()+config.getWindowSeconds());
        return verifyWindow(incidentId,executionId,beforeEnd,afterEnd);
    }
    public Result verifyWindow(UUID incidentId,UUID executionId,Instant beforeEnd,Instant afterEnd) {
        var i=incidents.findById(incidentId);
        if(Instant.now().isBefore(afterEnd))return new Result(false,Map.of("provider","prometheus","decision","INSUFFICIENT_DATA","reason","Observation window has not elapsed"));
        var provider=new com.incidentresolution.observability.PrometheusOperationalEvidenceProvider(config,json);
        var before=provider.collect(i.service().name(),i.environment(),beforeEnd.minusSeconds(config.getWindowSeconds()),beforeEnd);
        var after=provider.collect(i.service().name(),i.environment(),afterEnd.minusSeconds(config.getWindowSeconds()),afterEnd);
        List<Map<String,Object>> evidence=new ArrayList<>();boolean passed=true,missing=false;int required=0;
        for(int n=0;n<after.size();n++){
            var a=after.get(n);var b=before.get(n);boolean mandatory=config.getChecks().get(a.metric()).isRequired();
            boolean insufficient=a.value()==null||b.value()==null;boolean ok=!insufficient&&a.status().equals("HEALTHY");
            if(mandatory){required++;passed&=ok;missing|=insufficient;}
            Map<String,Object> row=new LinkedHashMap<>();row.put("metric",a.metric());row.put("unit",a.unit());row.put("beforeValue",b.value());row.put("afterValue",a.value());row.put("threshold",a.threshold());row.put("required",mandatory);row.put("status",insufficient?"INSUFFICIENT_DATA":ok?"PASSED":"FAILED");row.put("before",b);row.put("after",a);evidence.add(row);
        }
        passed&=required>0;
        return new Result(passed,Map.of("provider","prometheus","simulated",false,"decision",passed?"PASSED":missing||required==0?"INSUFFICIENT_DATA":"FAILED","checks",evidence,"executionId",executionId,"message","Every required metric must cover both windows and stay within its threshold after recovery"));
    }
    public static Map<String,Object> evaluate(JsonNode response,double threshold,Instant now,int maxAge) {
        if(!"success".equals(response.path("status").asText())||response.path("warnings").size()>0||!"vector".equals(response.path("data").path("resultType").asText()))return Map.of("passed",false,"error","INVALID_MONITORING_RESPONSE");
        var samples=response.path("data").path("result");if(!samples.isArray()||samples.isEmpty())return Map.of("passed",false,"error","NO_DATA");
        List<Map<String,Object>> values=new ArrayList<>();boolean passed=true;
        for(var sample:samples) {
            var v=sample.path("value");if(!v.isArray()||v.size()!=2||!v.get(0).isNumber())return Map.of("passed",false,"error","INVALID_SAMPLE");
            double timestamp=v.get(0).asDouble(),value;try{value=Double.parseDouble(v.get(1).asText());}catch(Exception e){return Map.of("passed",false,"error","INVALID_VALUE");}
            double age=now.toEpochMilli()/1000.0-timestamp;
            if(!Double.isFinite(value)||!Double.isFinite(timestamp)||value<0||age>maxAge||age< -5)return Map.of("passed",false,"error","STALE_OR_INVALID_SAMPLE");
            boolean ok=value<=threshold;passed&=ok;values.add(Map.of("value",value,"timestamp",timestamp,"passed",ok));
        }
        return Map.of("passed",passed,"samples",values);
    }
    private static String escape(String v){return v.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n");}
}
