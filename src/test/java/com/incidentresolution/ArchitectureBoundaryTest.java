package com.incidentresolution;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureBoundaryTest {
    @Test
    void diagnosticClassesCannotDirectlyReferenceExecutionOrClusterClients() throws Exception {
        Path root = Path.of(IncidentResolutionApplication.class.getResource("IncidentResolutionApplication.class").toURI()).getParent();
        for (String module : new String[]{"ai", "analysis"}) {
            try (var files = Files.walk(root.resolve(module))) {
                var classes = files.filter(path -> path.toString().endsWith(".class")).toList();
                assertThat(classes).isNotEmpty();
                for (Path file : classes) {
                    // JVM symbolic references include internal class names even for method-local calls.
                    String symbols = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                    assertThat(symbols).as(file.getFileName().toString()).doesNotContain(
                        "io/fabric8/", "java/lang/ProcessBuilder", "remediationexecution/control/",
                        "remediationexecution/service/RemediationExecutionService",
                        "remediationexecution/service/RemediationExecutor");
                }
            }
        }
    }
}
