package com.incidentresolution.observability;
import com.incidentresolution.alert.service.AlertService;import com.incidentresolution.alert.dto.AlertRequest;import com.incidentresolution.alert.entity.Alert;import com.incidentresolution.common.model.Actor;import com.incidentresolution.common.error.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.time.*;import java.util.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;
import org.springframework.web.bind.annotation.*;import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequestMapping("/api/v1/integrations/prometheus")
public class PrometheusAlertController {
 public record MonitoringAlert(@NotBlank @Pattern(regexp="firing|resolved") String status,@NotNull Map<String,String> labels,Map<String,String> annotations,@NotNull @PastOrPresent OffsetDateTime startsAt,String fingerprint){}
 public record Webhook(@NotEmpty @Size(max=50) List<@Valid MonitoringAlert> alerts){}
 private final AlertService alerts;private final ObjectMapper json;
 public PrometheusAlertController(AlertService a,ObjectMapper j){alerts=a;json=j;}
 @PostMapping("/alerts") @PreAuthorize("hasRole('INGESTOR')") public Map<String,Object> ingest(@Valid @RequestBody Webhook hook){
  List<AlertRequest> normalized=hook.alerts().stream().filter(a->a.status().equals("firing")).map(this::normalize).toList();int created=0,duplicates=0;
  for(var r:normalized){try{alerts.ingest(r,Actor.system("prometheus-webhook"));created++;}catch(DomainException conflict){if(conflict.getStatusCode().value()!=409)throw conflict;duplicates++;}}
  return Map.of("created",created,"duplicates",duplicates,"resolvedNotificationsIgnored",hook.alerts().size()-normalized.size());
 }
 public AlertRequest normalize(MonitoringAlert a){String service=a.labels().get("service"),environment=a.labels().get("environment");if(service==null||environment==null||service.isBlank()||environment.isBlank()||service.length()>200||environment.length()>100||a.labels().size()>50||a.labels().toString().length()>8000||a.labels().getOrDefault("alertname","").length()>200)throw DomainException.invalid("Monitoring alerts require bounded service and environment labels");
  String message=a.annotations()==null?null:a.annotations().get("summary");if(message==null||message.isBlank())message=a.labels().getOrDefault("alertname","Monitoring alert");if(message.length()>4000)throw DomainException.invalid("Alert summary too long");
  String key;try{key=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((new TreeMap<>(a.labels()).toString()+a.startsAt().toInstant()).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}
  Alert.Severity severity=switch(a.labels().getOrDefault("severity","warning").toLowerCase(Locale.ROOT)){case "critical","high"->Alert.Severity.CRITICAL;case "info","low"->Alert.Severity.INFO;default->Alert.Severity.WARNING;};
  return new AlertRequest("prometheus",key,service,environment,severity,message,a.startsAt(),"monitoring",a.labels().getOrDefault("alertname","monitoring"),null,null,null,null,null,json.valueToTree(Map.of("monitoring",true,"alertname",a.labels().getOrDefault("alertname","monitoring"))));
 }
}
