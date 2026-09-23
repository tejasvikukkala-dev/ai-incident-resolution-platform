package com.incidentresolution.ai.service;
import com.fasterxml.jackson.databind.JsonNode;
import com.incidentresolution.ai.model.MetricEvidence;
import java.util.*;
import java.time.Instant;
/** Stable order and explicit availability; historical evidence cannot populate this manifest. */
public final class EvidenceManifest {
    private EvidenceManifest(){}
    public static final Map<String,String> REQUIRED=Map.of("cpu","ratio","memory","ratio","latency","seconds","http-error-rate","ratio");
    public static List<MetricEvidence> build(JsonNode current){
        Map<String,MetricEvidence> metrics=new TreeMap<>();
        for(JsonNode n:current.path("operationalContext").path("operationalEvidence")){
            String name=n.path("metric").asText();
            if(name.isBlank()||metrics.containsKey(name))throw new RcaValidator.GroundingException(List.of("Conflicting or duplicate current metric: "+name));
            boolean value=n.path("value").isNumber()&&Double.isFinite(n.path("value").asDouble());
            boolean available=value&&Set.of("HEALTHY","BREACHED").contains(n.path("status").asText());
            String unit=n.path("unit").asText();
            if(available){
                if(!n.path("threshold").isNumber()||!Double.isFinite(n.path("threshold").asDouble())||n.path("source").asText().isBlank()||unit.isBlank()||REQUIRED.containsKey(name)&&!REQUIRED.get(name).equals(unit))
                    throw new RcaValidator.GroundingException(List.of("Invalid units/source/threshold for "+name));
                try{var start=Instant.parse(n.path("windowStart").asText());var end=Instant.parse(n.path("windowEnd").asText());Instant.parse(n.path("observedAt").asText());if(start.isAfter(end))throw new IllegalArgumentException();}
                catch(Exception e){throw new RcaValidator.GroundingException(List.of("Invalid observation window for "+name));}
                boolean breached=n.path("value").decimalValue().compareTo(n.path("threshold").decimalValue())>0;
                if(breached!=n.path("status").asText().equals("BREACHED"))throw new RcaValidator.GroundingException(List.of("Conflicting threshold/status for "+name));
            }else if(value)throw new RcaValidator.GroundingException(List.of("Conflicting availability/value for "+name));
            metrics.put(name,new MetricEvidence(name,available?n.path("value").decimalValue():null,unit,
                nullable(n,"windowStart"),nullable(n,"windowEnd"),nullable(n,"observedAt"),nullable(n,"source"),
                n.path("threshold").isNumber()?n.path("threshold").decimalValue():null,available,REQUIRED.containsKey(name)));
        }
        REQUIRED.forEach((name,unit)->metrics.putIfAbsent(name,new MetricEvidence(name,null,unit,null,null,null,null,null,false,true)));
        return List.copyOf(metrics.values());
    }
    private static String nullable(JsonNode n,String key){return n.path(key).isTextual()?n.path(key).asText():null;}
}
