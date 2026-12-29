package com.incidentresolution.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Best-effort minimization for structured evidence and free-form operational messages. */
@Component
public class EvidenceSanitizer {
    private static final String KEYS = "password|secret|token|authorization|cookie|credential|api.?key";
    private static final Pattern FIELD = Pattern.compile(KEYS, Pattern.CASE_INSENSITIVE);
    private static final Pattern AUTH = Pattern.compile("(?i)\\b(bearer|basic)\\s+[^\\s,;\\\"]+");
    private static final Pattern ASSIGNMENT = Pattern.compile(
        "(?i)(\\b[\\w.-]*(?:" + KEYS + ")[\\w.-]*[\\\"']?\\s*[:=]\\s*)"
        + "(?:\\\"[^\\\"\\r\\n]*\\\"|'[^'\\r\\n]*'|[^\\s,;]+)");
    private final ObjectMapper json;

    public EvidenceSanitizer(ObjectMapper json) {
        this.json = json;
    }

    public static String redact(String text) {
        return ASSIGNMENT.matcher(AUTH.matcher(text).replaceAll("$1 [REDACTED]"))
            .replaceAll("$1[REDACTED]");
    }

    public JsonNode clean(Object value) {
        return cleanNode(json.valueToTree(value), 0);
    }

    private JsonNode cleanNode(JsonNode node, int depth) {
        if (depth > 10) return TextNode.valueOf("[depth limited]");
        if (node.isObject()) {
            var out = json.createObjectNode();
            node.fields().forEachRemaining(entry -> {
                if (!FIELD.matcher(entry.getKey()).find()) {
                    out.set(entry.getKey(), cleanNode(entry.getValue(), depth + 1));
                }
            });
            return out;
        }
        if (node.isArray()) {
            var out = json.createArrayNode();
            for (int i = 0; i < Math.min(30, node.size()); i++) out.add(cleanNode(node.get(i), depth + 1));
            return out;
        }
        if (!node.isTextual()) return node;
        String safe = redact(node.asText());
        return TextNode.valueOf(safe.substring(0, Math.min(safe.length(), 1200)));
    }
}
