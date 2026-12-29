package com.incidentresolution.ai.service;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThat;

class EvidenceWindowTest {
    @Test
    void keepsTriggerAndLatestEventsInOrder() {
        var entries = IntStream.range(0, 100).boxed().toList();
        var selected = RagService.evidenceWindow(entries);
        assertThat(selected).hasSize(30).startsWith(0, 71).endsWith(99).isSorted();
        assertThat(RagService.evidenceWindow(selected)).isEqualTo(selected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer sample+value==", "password='sample value'",
        "access_token=sample", "api-key: sample", "Authorization: Basic sample=="})
    void masksEmbeddedCredentials(String example) {
        assertThat(EvidenceSanitizer.redact("timeout " + example))
            .startsWith("timeout ").contains("[REDACTED]").doesNotContain("sample");
    }
}
