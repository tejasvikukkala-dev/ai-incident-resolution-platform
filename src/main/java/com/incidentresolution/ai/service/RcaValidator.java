package com.incidentresolution.ai.service;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Component;
@Component
public class RcaValidator {
    private final ObjectMapper json; private final SafeActionPolicy actions;
    public RcaValidator(ObjectMapper json,SafeActionPolicy actions){this.json=json;this.actions=actions;}
    public RcaResult parse(String content,AiContext context) {
        try {
            JsonNode tree = json.reader()
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readTree(content);
            if(!tree.isObject() || !tree.path("confidenceScore").isNumber())throw new IllegalArgumentException("Wrong RCA field types");
            for(String field:List.of("incidentSummary","probableRootCause","riskAssessment","reasoningSummary"))
                if(!tree.path(field).isTextual())throw new IllegalArgumentException("Wrong text type");
            for(JsonNode action:tree.path("recommendedActions")) {
                if(!action.path("parameters").isObject())throw new IllegalArgumentException("Invalid parameters");
                action.path("parameters").elements().forEachRemaining(value->{if(!value.isTextual())throw new IllegalArgumentException("Parameter values must be strings");});
            }
            if(!tree.path("evidenceAssessment").isArray())throw new GroundingException(List.of("Missing evidenceAssessment array"));
            for(var a:tree.path("evidenceAssessment"))if(!a.path("metric").isTextual()||!a.path("supplied").isBoolean()||!a.has("observedValue")||!(a.path("observedValue").isNumber()||a.path("observedValue").isNull())||!a.path("interpretation").isTextual())
                throw new GroundingException(List.of("Invalid evidenceAssessment field types"));
            RcaResult r=json.readerFor(RcaResult.class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(content);
            text(r.incidentSummary());text(r.probableRootCause());text(r.riskAssessment());text(r.reasoningSummary());
            if(r.confidenceScore()==null || r.confidenceScore().compareTo(BigDecimal.ZERO)<0 || r.confidenceScore().compareTo(BigDecimal.ONE)>0)
                throw new IllegalArgumentException("Confidence out of range");
            if(r.supportingEvidence()==null || r.supportingEvidence().isEmpty() || r.supportingEvidence().size()>30 || !context.evidenceCatalog().keySet().containsAll(r.supportingEvidence()))
                throw new IllegalArgumentException("Unsupported evidence reference");
            if (new HashSet<>(r.supportingEvidence()).size() != r.supportingEvidence().size()
                    || r.supportingEvidence().stream().allMatch(ref -> ref.startsWith("history:"))) {
                throw new GroundingException(List.of("Cite unique references including current evidence"));
            }
            if(r.recommendedActions()==null || r.recommendedActions().isEmpty() || r.recommendedActions().size()>5) throw new IllegalArgumentException("Missing actions");
            for(var a:r.recommendedActions()){if(a==null)throw new IllegalArgumentException("Null action");text(a.reason());actions.validate(a.actionType(),a.parameters());
                if("QUERIED".equals(context.currentIncidentEvidence().path("operationalContext").path("monitoringStatus").asText())){
                    String supplied=context.currentIncidentEvidence().toString().toLowerCase(Locale.ROOT);
                    for(var target:a.parameters().entrySet())if(!Set.of("replicas","revision").contains(target.getKey())&&!supplied.contains(target.getValue().toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Action target is not supplied by current evidence");
                }}
            if(r.additionalDataRequired()==null || r.additionalDataRequired().size()>20)throw new IllegalArgumentException("Missing uncertainty data");
            r.additionalDataRequired().forEach(RcaValidator::text);
            if(r.confidenceScore().compareTo(new BigDecimal("0.5"))<0 && r.additionalDataRequired().isEmpty())throw new IllegalArgumentException("Low confidence needs more evidence");
            validateGrounding(r,context);
            return r;
        }catch(GroundingException e){throw e;}catch(Exception e){
            String code=switch(String.valueOf(e.getMessage())){
                case "Action target is not supplied by current evidence" -> "AI_INVALID_ACTION_TARGET";
                case "Unsupported evidence reference" -> "AI_INVALID_EVIDENCE_REFERENCE";
                case "Confidence out of range" -> "AI_INVALID_CONFIDENCE";
                case "Low confidence needs more evidence", "Missing uncertainty data" -> "AI_INVALID_UNCERTAINTY";
                default -> "AI_INVALID_STRUCTURE";
            };
            throw new InvalidRcaException(code);
        }
    }
    public void validateGrounding(RcaResult result,AiContext context){
        var manifest=context.evidenceManifest();List<String> errors=new ArrayList<>();
        Map<String,RcaResult.EvidenceAssessment> assessments=new HashMap<>();
        if(result.evidenceAssessment()==null)errors.add("Missing evidenceAssessment for all manifest metrics");
        else for(var a:result.evidenceAssessment()){
            if(a==null||a.metric()==null||assessments.putIfAbsent(a.metric(),a)!=null)errors.add("Duplicate/null evidence assessment");
        }
        for(var m:manifest){
            var a=assessments.remove(m.metric());
            if(a==null){errors.add("Missing assessment: "+m.metric());continue;}
            if(a.supplied()==null||a.supplied()!=m.availability())errors.add(m.metric()+": supplied must be "+m.availability());
            if(m.availability()?(a.observedValue()==null||a.observedValue().compareTo(m.value())!=0):a.observedValue()!=null)errors.add(m.metric()+": observedValue must match current manifest ("+m.value()+")");
            if(!m.interpretation().equals(a.interpretation()))errors.add(m.metric()+": interpretation must be "+m.interpretation());
        }
        if(!assessments.isEmpty())errors.add("Unknown metric assessment: "+assessments.keySet());
        List<String> prose=new ArrayList<>(List.of(result.incidentSummary(),result.probableRootCause(),result.reasoningSummary(),result.riskAssessment()));
        prose.addAll(result.additionalDataRequired());result.recommendedActions().forEach(a->prose.add(a.reason()));
        Map<String,String> aliases=Map.of("memory","memory|rss|ram","cpu","cpu|processor","latency","latency|p95|response time","http-error-rate","error rate|error ratio|http-error-rate|http errors");
        for(String text:prose)for(String clause:text.toLowerCase(Locale.ROOT).split("[.;\\n]|\\b(?:but|whereas|while)\\b")){
            for(var m:manifest)if(m.availability()){
                String names=aliases.getOrDefault(m.metric(),java.util.regex.Pattern.quote(m.metric()));
                if(java.util.regex.Pattern.compile("\\b(?:no|lack of)\\s+(?:"+names+")\\s+(?:data|metrics|evidence|measurements|readings|observations)\\b").matcher(clause).find())errors.add(m.metric()+": narrative denies supplied observations");
            }
            boolean missing=clause.matches(".*\\b(unavailable|missing|absent|not available|not supplied|not provided|not observed)\\b.*");
            if(missing)for(var m:manifest)if(m.availability()){
                String names=aliases.getOrDefault(m.metric(),java.util.regex.Pattern.quote(m.metric()));
                if(java.util.regex.Pattern.compile("\\b(?:"+names+")\\b").matcher(clause).find()||clause.matches(".*\\b(all metrics|operational evidence|current measurements)\\b.*"))
                    errors.add(m.metric()+": narrative claims supplied evidence is missing");
            }
        }
        if(!errors.isEmpty())throw new GroundingException(List.copyOf(new LinkedHashSet<>(errors)));
    }
    public static class GroundingException extends InvalidRcaException {
        private final List<String> violations;
        public GroundingException(List<String> violations){super("GROUNDING_FAILED");this.violations=List.copyOf(violations);}
        public List<String> violations(){return violations;}
    }
    public static class InvalidRcaException extends IllegalArgumentException {
        public InvalidRcaException(String code){super(code);}
    }
    public static void text(String s){if(s==null || s.isBlank() || s.length()>8000)throw new IllegalArgumentException("Invalid AI text");}
}
