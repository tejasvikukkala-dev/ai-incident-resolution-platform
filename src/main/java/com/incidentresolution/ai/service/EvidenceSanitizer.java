package com.incidentresolution.ai.service;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.stereotype.Component;
/** Minimize prompt data and redact common credential fields before storage or provider calls. */
@Component
public class EvidenceSanitizer {
    private final ObjectMapper json;
    public EvidenceSanitizer(ObjectMapper json){this.json=json;}
    public JsonNode clean(Object value){return cleanNode(json.valueToTree(value),0);}
    private JsonNode cleanNode(JsonNode node,int depth) {
        if(depth>10)return TextNode.valueOf("[depth limited]");
        if(node.isObject()) {ObjectNode out=json.createObjectNode();node.fields().forEachRemaining(e->{
            if(!e.getKey().matches("(?i).*(password|secret|token|authorization|cookie|credential|api.?key).*"))out.set(e.getKey(),cleanNode(e.getValue(),depth+1));});return out;}
        if(node.isArray()){ArrayNode out=json.createArrayNode();for(int i=0;i<Math.min(30,node.size());i++)out.add(cleanNode(node.get(i),depth+1));return out;}
        if(node.isTextual()) {String s=node.asText().replaceAll("(?i)(bearer\\s+)[A-Za-z0-9._-]+","$1[REDACTED]");return TextNode.valueOf(s.substring(0,Math.min(s.length(),1200)));}
        return node;
    }
}
