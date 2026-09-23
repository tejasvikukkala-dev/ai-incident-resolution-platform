import { remediationControlApi } from "../api/remediationControl";
import { useCan } from "../auth";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Typography, Alert, Stack, Button } from "@mui/material";
import { healthApi } from "../api/health";
import {
  PageTitle,
  Section,
  Badge,
  Loading,
  ErrorBox,
  date,
} from "../components/Common";
export default function Health() {
  const can = useCan("ADMIN");
  const qc = useQueryClient();
  const stop = useMutation({ mutationFn: remediationControlApi.stop, onSuccess: () => qc.invalidateQueries({queryKey: ["health"]}) });
  const q = useQuery({
    queryKey: ["health"],
    queryFn: healthApi.get,
    refetchInterval: 30000,
  });
  return (
    <>
      <PageTitle
        title="System health"
        subtitle="Dependency connectivity and configured intelligence providers."
      />
      <ErrorBox error={q.error} />
      {q.isPending ? (
        <Loading />
      ) : (
        q.data && (
          <>
            <div className="three-grid">
              {[
                "springBoot",
                "postgresql",
                "redis",
                "kafka",
                "ollama",
                "prometheus",
                "grafana",
              ].map((k) => (
                <Section
                  key={k}
                  title={
                    {
                      springBoot: "Spring Boot",
                      postgresql: "PostgreSQL",
                      redis: "Redis",
                      kafka: "Kafka",
                      ollama: "Ollama",
                      prometheus: "Prometheus",
                      grafana: "Grafana",
                    }[k]!
                  }
                >
                  <Badge value={q.data[k]} />
                </Section>
              ))}
            </div>
            {q.data.grafanaUrl &&
              /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?(\/|$)/.test(
                q.data.grafanaUrl,
              ) && (
                <Button
                  href={q.data.grafanaUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  variant="outlined"
                  sx={{ mb: 2 }}
                >
                  Open local Grafana
                </Button>
              )}
            <Section title="Remediation safety">
              <Alert severity={q.data.remediationControl?.realExecutionEnabled ? "warning" : "info"}>
                {q.data.remediationControl?.realExecutionEnabled ? "REAL KUBERNETES EXECUTION enabled" : "Real remediation disabled"}
              </Alert>
              <Typography>Emergency stop: {q.data.remediationControl?.emergencyStop ? "ACTIVE" : "Released"} · Production remediation disabled</Typography>
              {can && <Button color="error" variant="contained" disabled={stop.isPending} onClick={() => stop.mutate()}>Stop real remediation</Button>}
              <ErrorBox error={stop.error} />
            </Section>
            <Section title="Runtime configuration">
              <Stack gap={2}>
                <Typography>
                  AI model: {q.data.aiModel} ·{" "}
                  {q.data.aiModelAvailable ? "Available" : "Unavailable"}
                </Typography>
                <Typography>
                  Embedding model: {q.data.embeddingModel} ·{" "}
                  {q.data.embeddingModelAvailable ? "Available" : "Unavailable"}
                </Typography>
                <Typography>
                  Verification provider: {q.data.verificationProvider}
                </Typography>
                <Typography>Execution mode: {q.data.executionMode}</Typography>
                <Typography color="text.secondary">
                  Checked {date(q.data.checkedAt)}
                </Typography>
              </Stack>
            </Section>
            <Alert severity="info">
              Dry-run remediation does not change infrastructure. Simulated
              verification provides demo results; Prometheus verification
              requires configured monitoring metrics.
            </Alert>
          </>
        )
      )}
    </>
  );
}
