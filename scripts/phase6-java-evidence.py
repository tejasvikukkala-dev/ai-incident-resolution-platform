#!/usr/bin/env python3
"""Read-only live probe of the existing Java Phase 5 evidence provider. No Spring startup."""
from pathlib import Path
import subprocess
import tempfile
import zipfile
ROOT=Path(__file__).resolve().parents[1]
SOURCE='''
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.remediationexecution.service.VerificationProperties;
import com.incidentresolution.observability.PrometheusOperationalEvidenceProvider;
import java.time.Instant;
import java.util.LinkedHashMap;
public class Phase6EvidenceProbe {
 public static void main(String[] args)throws Exception {
  var config=new VerificationProperties();config.setProvider("prometheus");
  var checks=new LinkedHashMap<String,VerificationProperties.Check>();
  String[] names={"http-error-rate","latency","cpu","memory"};
  String[] metrics={"incident:http_error_ratio","incident:http_latency_p95_seconds","incident:cpu_utilization_ratio","incident:memory_utilization_ratio"};
  double[] thresholds={0.01,0.5,0.85,0.9};
  for(int n=0;n<4;n++){var check=new VerificationProperties.Check();check.setQuery(metrics[n]+"{service=\\"{service}\\",environment=\\"{environment}\\"}");check.setThreshold(thresholds[n]);check.setUnit(n==1?"seconds":"ratio");checks.put(names[n],check);}
  config.setChecks(checks);var json=new ObjectMapper().findAndRegisterModules();
  var end=Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
  var evidence=new PrometheusOperationalEvidenceProvider(config,json).collect("demo-service","local",end.minusSeconds(30),end);
  System.out.println(json.writerWithDefaultPrettyPrinter().writeValueAsString(evidence));
  if(evidence.size()!=4||evidence.stream().anyMatch(e->e.value()==null||e.samples()<7||!e.status().equals("HEALTHY")))throw new IllegalStateException("Required real baseline evidence unavailable or outside thresholds");

 }
}
'''
with tempfile.TemporaryDirectory(prefix='phase6-evidence-') as directory:
    directory=Path(directory)
    with zipfile.ZipFile(ROOT/'target/incident-resolution-0.1.0-SNAPSHOT.jar') as archive:
        for name in archive.namelist():
            if name.startswith('BOOT-INF/lib/') and name.endswith('.jar') and '..' not in Path(name).parts:
                archive.extract(name,directory)
    source=directory/'Phase6EvidenceProbe.java';source.write_text(SOURCE)
    classpath=str(ROOT/'target/classes')+':'+str(directory/'BOOT-INF/lib/*')
    subprocess.run(['javac','-cp',classpath,str(source)],check=True,timeout=30)
    subprocess.run(['java','-cp',str(directory)+':'+classpath,'Phase6EvidenceProbe'],check=True,timeout=30)
