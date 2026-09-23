package com.incidentresolution.ai.provider;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.ai.service.AiTelemetry;
import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class OllamaClient {
    private final AiProperties config; private final ObjectMapper json; private final AiTelemetry telemetry;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    public OllamaClient(AiProperties config,ObjectMapper json,AiTelemetry telemetry) {
        this.config=config;this.json=json;this.telemetry=telemetry;
        if(config.getTimeout()==null || config.getTimeout().isNegative() || config.getTimeout().isZero() || config.getTimeout().compareTo(Duration.ofSeconds(120))>0)
            throw new IllegalArgumentException("AI timeout must be positive and at most 120 seconds");
        URI uri=URI.create(config.getBaseUrl());
        if(!Set.of("http","https").contains(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null)
            throw new IllegalArgumentException("Invalid Ollama base URL");
    }
    public <T> T call(String path,String model,String capability,UUID incident,Map<String,Object> body,
                      java.util.function.Function<JsonNode,T> validate) {
        for(int attempt=1;attempt<=limit(capability);attempt++) {
            var start=OffsetDateTime.now(); JsonNode response=null; String error="AI_UNAVAILABLE";
            try {
                var request=HttpRequest.newBuilder(URI.create(config.getBaseUrl()+path)).timeout(config.getTimeout())
                    .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
                var wire=http.send(request,HttpResponse.BodyHandlers.ofString());
                if(wire.statusCode()!=200) throw new AiUnavailableException("AI_HTTP_"+wire.statusCode());
                error="AI_INVALID_RESPONSE";
                if(wire.body().length()>2000000) throw new IllegalArgumentException("Oversized response");
                response=json.readTree(wire.body());T result=validate.apply(response);
                telemetry.record(incident,"ollama",model,capability,start,true,null,tokens(response,"prompt_eval_count"),tokens(response,"eval_count"));
                return result;
            } catch(InterruptedException e) {
                Thread.currentThread().interrupt();throw new AiUnavailableException("AI_INTERRUPTED");
            } catch(Exception e) {
                if(e instanceof com.incidentresolution.ai.service.RcaValidator.InvalidRcaException)error=e.getMessage();
                telemetry.record(incident,"ollama",model,capability,start,false,error,tokens(response,"prompt_eval_count"),tokens(response,"eval_count"));
                if(e instanceof com.incidentresolution.ai.service.RcaValidator.GroundingException grounding)throw grounding;
                if(attempt==limit(capability)) throw new AiUnavailableException(error+": check provider connectivity/model or retry analysis");
            }
        }
        throw new AiUnavailableException("AI_UNAVAILABLE");
    }
    // RCA owns one corrective retry. Transport/parser must not multiply those two model calls.
    private int limit(String capability){return Set.of("analysis","recommendation").contains(capability)?1:config.getAttempts();}
    public void grounding(UUID incident,String model,int attempt,String status,Object manifest,String raw,Object violations){
        try{telemetry.grounding(incident,model,attempt,status,json.writeValueAsString(manifest),raw,json.writeValueAsString(violations));}
        catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new AiUnavailableException("GROUNDING_AUDIT_FAILED");}
    }
    private Integer tokens(JsonNode node,String field){return node!=null&&node.has(field)?node.get(field).intValue():null;}
}
