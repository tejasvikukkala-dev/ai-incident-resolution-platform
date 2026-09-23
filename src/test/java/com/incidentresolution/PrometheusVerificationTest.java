package com.incidentresolution;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.remediationexecution.service.PrometheusVerificationProvider;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;
class PrometheusVerificationTest {
 private final ObjectMapper json=new ObjectMapper();private final Instant now=Instant.ofEpochSecond(1000);
 private java.util.Map<String,Object> check(String values)throws Exception{return PrometheusVerificationProvider.evaluate(json.readTree("{\"status\":\"success\",\"data\":{\"resultType\":\"vector\",\"result\":"+values+"}}"),10,now,60);}
 @Test void belowThresholdPasses()throws Exception{assertThat(check("[{\"value\":[1000,\"9\"]}]").get("passed")).isEqualTo(true);}
 @Test void anyBreachingSeriesFails()throws Exception{assertThat(check("[{\"value\":[1000,\"9\"]},{\"value\":[1000,\"11\"]}]").get("passed")).isEqualTo(false);}
 @Test void missingDataFails()throws Exception{assertThat(check("[]").get("error")).isEqualTo("NO_DATA");}
 @Test void staleDataFails()throws Exception{assertThat(check("[{\"value\":[900,\"1\"]}]").get("passed")).isEqualTo(false);}
 @Test void nonFiniteDataFails()throws Exception{assertThat(check("[{\"value\":[1000,\"NaN\"]}]").get("passed")).isEqualTo(false);}
 @Test void futureDataFails()throws Exception{assertThat(check("[{\"value\":[1100,\"1\"]}]").get("passed")).isEqualTo(false);}
 @Test void malformedSampleFails()throws Exception{assertThat(check("[{\"value\":[\"unknown\",\"1\"]}]").get("passed")).isEqualTo(false);}
 @Test void errorResponseFails()throws Exception{assertThat(PrometheusVerificationProvider.evaluate(json.readTree("{\"status\":\"error\"}"),10,now,60).get("passed")).isEqualTo(false);}

 @Test void queriesPrometheusOverHttpAndFailsOnOutage()throws Exception{
  var server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
  var observed=new java.util.concurrent.atomic.AtomicReference<String>();
  server.createContext("/api/v1/query_range",exchange->{observed.set(exchange.getRequestURI().getQuery());var params=new java.util.HashMap<String,String>();for(String pair:exchange.getRequestURI().getQuery().split("&")){String[] parts=pair.split("=",2);params.put(parts[0],parts[1]);}long start=Long.parseLong(params.get("start")),end=Long.parseLong(params.get("end"));var samples=json.createArrayNode();for(long t=start;t<=end;t+=5)samples.add(json.createArrayNode().add(t).add("2"));byte[] body=("{\"status\":\"success\",\"data\":{\"resultType\":\"matrix\",\"result\":[{\"values\":"+samples+"}]}}").getBytes(java.nio.charset.StandardCharsets.UTF_8);exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();});server.start();
  var config=new com.incidentresolution.remediationexecution.service.VerificationProperties();config.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort());
  var check=new com.incidentresolution.remediationexecution.service.VerificationProperties.Check();check.setQuery("lag{service=\"{service}\",environment=\"{environment}\"}");check.setThreshold(10);config.setChecks(java.util.Map.of("lag",check));
  var incidents=org.mockito.Mockito.mock(com.incidentresolution.incident.service.IncidentService.class);var incident=org.mockito.Mockito.mock(com.incidentresolution.incident.dto.IncidentResponse.class);
  org.mockito.Mockito.when(incident.service()).thenReturn(new com.incidentresolution.incident.dto.IncidentResponse.ServiceRef(java.util.UUID.randomUUID(),"orders"));org.mockito.Mockito.when(incident.environment()).thenReturn("dev");org.mockito.Mockito.when(incidents.findById(org.mockito.ArgumentMatchers.any())).thenReturn(incident);
  var provider=new PrometheusVerificationProvider(config,incidents,json);
  try{assertThat(provider.verify(java.util.UUID.randomUUID(),java.util.UUID.randomUUID()).passed()).isTrue();assertThat(observed.get()).contains("orders","dev","lookback_delta");}finally{server.stop(0);}
  var failed=provider.verify(java.util.UUID.randomUUID(),java.util.UUID.randomUUID());assertThat(failed.passed()).isFalse();assertThat(failed.details().toString()).contains("INSUFFICIENT_DATA");
 }
}
