package com.incidentresolution.remediationexecution.control;

import java.util.*;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component @Validated @ConfigurationProperties("app.remediation")
public class RemediationSettings {
    @Pattern(regexp="simulated|kubernetes") private String provider="simulated";
    private boolean enabled=false;
    private String kubeconfig=".local/kubernetes/incident-remediator.kubeconfig.json";
    private String endpoint="https://127.0.0.1:50540";
    private Set<String> allowedNamespaces=new HashSet<>(Set.of("incident-demo"));
    private Set<String> allowedDeployments=new HashSet<>(Set.of("demo-service"));
    private Set<String> allowedServices=new HashSet<>(Set.of("demo-service"));
    @Min(1) @Max(5) private int minReplicas=1;
    @Min(1) @Max(5) private int maxReplicas=5;
    @Min(1) @Max(2) private int maxScaleDelta=2;
    @Min(1) @Max(5) private int maxAttempts=3;
    @Min(30) @Max(3600) private int cooldownSeconds=300;
    @Min(30) @Max(600) private int approvalSeconds=300;
    @Min(5) @Max(90) private int readinessSeconds=60;
    public String getProvider(){return provider;} public void setProvider(String v){provider=v;}
    public boolean isEnabled(){return enabled;} public void setEnabled(boolean v){enabled=v;}
    public String getKubeconfig(){return kubeconfig;}public void setKubeconfig(String v){kubeconfig=v;}
    public String getEndpoint(){return endpoint;}public void setEndpoint(String v){endpoint=v;}
    public Set<String> getAllowedNamespaces(){return allowedNamespaces;}public void setAllowedNamespaces(Set<String> v){allowedNamespaces=v;}
    public Set<String> getAllowedDeployments(){return allowedDeployments;}public void setAllowedDeployments(Set<String> v){allowedDeployments=v;}
    public Set<String> getAllowedServices(){return allowedServices;}public void setAllowedServices(Set<String> v){allowedServices=v;}
    public int getMinReplicas(){return minReplicas;}public void setMinReplicas(int v){minReplicas=v;}
    public int getMaxReplicas(){return maxReplicas;}public void setMaxReplicas(int v){maxReplicas=v;}
    public int getMaxScaleDelta(){return maxScaleDelta;}public void setMaxScaleDelta(int v){maxScaleDelta=v;}
    public int getMaxAttempts(){return maxAttempts;}public void setMaxAttempts(int v){maxAttempts=v;}
    public int getCooldownSeconds(){return cooldownSeconds;}public void setCooldownSeconds(int v){cooldownSeconds=v;}
    public int getApprovalSeconds(){return approvalSeconds;}public void setApprovalSeconds(int v){approvalSeconds=v;}
    public int getReadinessSeconds(){return readinessSeconds;}public void setReadinessSeconds(int v){readinessSeconds=v;}
}
