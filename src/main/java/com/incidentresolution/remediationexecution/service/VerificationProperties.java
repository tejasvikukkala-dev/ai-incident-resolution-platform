package com.incidentresolution.remediationexecution.service;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import org.springframework.boot.context.properties.ConfigurationProperties;
@Component @Validated @ConfigurationProperties("app.verification")
public class VerificationProperties {
    @Pattern(regexp="simulated|prometheus") private String provider="simulated";
    private String baseUrl="http://127.0.0.1:9090";
    private String bearerToken="";
    @Min(1) @Max(5) private int timeoutSeconds=2;
    @Min(1) @Max(300) private int maxAgeSeconds=60;
    @Valid private Map<String,Check> checks=new LinkedHashMap<>();
    @Min(10) @Max(300) private int windowSeconds=30;
    @Min(0) @Max(300) private int settlingSeconds=30;
    public int getWindowSeconds(){return windowSeconds;}public void setWindowSeconds(int v){windowSeconds=v;}
    public int getSettlingSeconds(){return settlingSeconds;}public void setSettlingSeconds(int v){settlingSeconds=v;}
    public static class Check {
        private boolean required=true;public boolean isRequired(){return required;}public void setRequired(boolean v){required=v;}
        private String unit="ratio";public String getUnit(){return unit;}public void setUnit(String v){unit=v;}
        @NotBlank private String query;@DecimalMin("0") private double threshold;
        public String getQuery(){return query;}public void setQuery(String v){query=v;}
        public double getThreshold(){return threshold;}public void setThreshold(double v){threshold=v;}
    }
    public String getProvider(){return provider;}public void setProvider(String v){provider=v;}
    public String getBaseUrl(){return baseUrl;}public void setBaseUrl(String v){baseUrl=v;}
    public String getBearerToken(){return bearerToken;}public void setBearerToken(String v){bearerToken=v;}
    public int getTimeoutSeconds(){return timeoutSeconds;}public void setTimeoutSeconds(int v){timeoutSeconds=v;}
    public int getMaxAgeSeconds(){return maxAgeSeconds;}public void setMaxAgeSeconds(int v){maxAgeSeconds=v;}
    public Map<String,Check> getChecks(){return checks;}public void setChecks(Map<String,Check> v){checks=v;}
}
