package com.incidentresolution.observability;
import com.fasterxml.jackson.databind.*;
import com.incidentresolution.remediationexecution.service.VerificationProperties;
import java.net.*;import java.net.http.*;import java.nio.charset.StandardCharsets;import java.time.*;import java.util.*;
import org.springframework.stereotype.Component;
@Component
public class PrometheusOperationalEvidenceProvider implements OperationalEvidenceProvider {
 private final VerificationProperties config;private final ObjectMapper json;private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
 public PrometheusOperationalEvidenceProvider(VerificationProperties config,ObjectMapper json){this.config=config;this.json=json;}
 public List<Evidence> collect(String service,String environment,Instant start,Instant end){
  List<Evidence> result=new ArrayList<>();
  for(var entry:config.getChecks().entrySet()){
   var c=entry.getValue();String query=c.getQuery().replace("{service}",escape(service)).replace("{environment}",escape(environment));
   try{
    if(!c.getQuery().contains("{service}")||!c.getQuery().contains("{environment}"))throw new IllegalArgumentException();
    String url=config.getBaseUrl().replaceAll("/+$","")+"/api/v1/query_range?query="+URLEncoder.encode(query,StandardCharsets.UTF_8)+"&start="+start.getEpochSecond()+"&end="+end.getEpochSecond()+"&step=5&lookback_delta=10s";
    var req=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(config.getTimeoutSeconds())).GET();if(!config.getBearerToken().isBlank())req.header("Authorization","Bearer "+config.getBearerToken());
    var response=http.send(req.build(),HttpResponse.BodyHandlers.ofString());if(response.statusCode()!=200)throw new IllegalArgumentException();
    result.add(parse(entry.getKey(),c.getUnit(),c.getThreshold(),start,end,json.readTree(response.body())));
   }catch(InterruptedException e){Thread.currentThread().interrupt();result.add(missing(entry.getKey(),c.getUnit(),c.getThreshold(),start,end,"Monitoring interrupted"));}
   catch(Exception e){result.add(missing(entry.getKey(),c.getUnit(),c.getThreshold(),start,end,"Monitoring unavailable or invalid response"));}
  }return result;
 }
 public static Evidence parse(String metric,String unit,double threshold,Instant start,Instant end,JsonNode response){
  var data=response.path("data");var series=data.path("result");
  if(!response.path("status").asText().equals("success")||response.path("warnings").size()>0||!data.path("resultType").asText().equals("matrix")||!series.isArray()||series.isEmpty())return missing(metric,unit,threshold,start,end,"No valid range evidence");
  double worst=Double.NEGATIVE_INFINITY;int count=0;
  for(var row:series){var values=row.path("values");if(!values.isArray()||values.size()<2)return missing(metric,unit,threshold,start,end,"Insufficient samples");double previous=start.getEpochSecond()-5;
   for(var sample:values){if(!sample.isArray()||sample.size()!=2||!sample.get(0).isNumber())return missing(metric,unit,threshold,start,end,"Malformed sample");double time=sample.get(0).asDouble(),value;
    try{value=Double.parseDouble(sample.get(1).asText());}catch(Exception e){return missing(metric,unit,threshold,start,end,"Invalid value");}
    if(!Double.isFinite(time)||!Double.isFinite(value)||value<0||time<start.getEpochSecond()||time>end.getEpochSecond()+1||time<=previous||time-previous>10)return missing(metric,unit,threshold,start,end,"Invalid or incomplete sampling window");
    worst=Math.max(worst,value);previous=time;count++;
   }if(previous<end.getEpochSecond()-5)return missing(metric,unit,threshold,start,end,"Incomplete sampling window");
  }
  return new Evidence(metric,worst,unit,start,end,Instant.now(),"prometheus",threshold,worst<=threshold?"HEALTHY":"BREACHED",count,"Maximum value across every series/sample in the window");
 }
 private static Evidence missing(String metric,String unit,double threshold,Instant start,Instant end,String reason){return new Evidence(metric,null,unit,start,end,Instant.now(),"prometheus",threshold,"INSUFFICIENT_DATA",0,reason);}
 private static String escape(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n");}
}
