import { useQuery } from "@tanstack/react-query";
import {
  Table,
  TableHead,
  TableBody,
  TableRow,
  TableCell,
  TableContainer,
  Typography,
  Alert,
  Stack,
} from "@mui/material";
import { observabilityApi } from "../api/observability";
import {
  Section,
  Loading,
  ErrorBox,
  Empty,
  Badge,
  date,
  DocumentView,
} from "./Common";
import type { Json } from "../api/types";
const measured = (value: unknown) => typeof value === "number" && Number.isFinite(value) ? value.toLocaleString(undefined, { maximumFractionDigits: 6 }) : "Unavailable";

export function VerificationEvidence({ value }: { value: Json }) {
  return value?.checks?.length ? (
    <>
      <Typography mb={2}>{value.message}</Typography>
      <TableContainer>
        <Table size="small">
          <TableHead>
            <TableRow>
              {[
                "Metric",
                "Before",
                "After",
                "Threshold",
                "Required",
                "Decision",
                "Observed window",
              ].map((h) => (
                <TableCell key={h}>{h}</TableCell>
              ))}
            </TableRow>
          </TableHead>
          <TableBody>
            {value.checks.map((e: Json) => (
              <TableRow key={e.metric}>
                <TableCell>{e.metric}</TableCell>
                <TableCell>
                  {measured(e.beforeValue)} {e.unit}
                </TableCell>
                <TableCell>
                  {measured(e.afterValue)} {e.unit}
                </TableCell>
                <TableCell>{e.threshold}</TableCell>
                <TableCell>{e.required ? "Yes" : "Optional"}</TableCell>
                <TableCell>
                  <Badge value={e.status} />
                </TableCell>
                <TableCell>
                  {date(e.after?.windowStart)} – {date(e.after?.windowEnd)}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
      <details>
        <summary>Verification evidence and explanation</summary>
        <DocumentView value={value} />
      </details>
    </>
  ) : (
    <DocumentView value={value} />
  );
}
export default function OperationalEvidence({ id }: { id: string }) {
  const q = useQuery({
    queryKey: ["operational-context", id],
    queryFn: () => observabilityApi.context(id),
    staleTime: 30000,
    retry: false,
  });
  return (
    <>
      <Section title="Operational evidence">
        <Typography color="text.secondary" mb={2}>
          Current monitoring window. The evidence snapshot used for RCA is
          preserved with that analysis.
        </Typography>
        <ErrorBox error={q.error} />
        {q.isPending ? (
          <Loading />
        ) : q.data?.operationalEvidence?.length ? (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  {[
                    "Metric",
                    "Measured maximum",
                    "Threshold",
                    "Status",
                    "Source",
                    "Observation time",
                  ].map((h) => (
                    <TableCell key={h}>{h}</TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {q.data.operationalEvidence.map((e: Json) => (
                  <TableRow key={e.metric}>
                    <TableCell>{e.metric}</TableCell>
                    <TableCell>
                      {measured(e.value)} {e.unit}
                    </TableCell>
                    <TableCell>{e.threshold}</TableCell>
                    <TableCell>
                      <Badge value={e.status} />
                    </TableCell>
                    <TableCell>{e.source}</TableCell>
                    <TableCell>{date(e.observedAt)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        ) : (
          <Empty text="Operational monitoring is not configured; no metric observations are claimed." />
        )}
      </Section>
      <Section title="Recent deployment changes">
        <Alert severity="info" sx={{ mb: 2 }}>
          Recent correlated changes are context, not proof of causation.
        </Alert>
        {q.data?.recentDeploymentChanges?.length ? (
          q.data.recentDeploymentChanges.map((d: Json) => (
            <Stack key={d.id} gap={1} mb={2}>
              <Typography fontWeight={600}>
                {d.service} · {d.version} · {d.status}
              </Typography>
              <Typography>
                {date(d.deployed_at)} ·{" "}
                {Math.round(d.seconds_before_incident / 60)} minutes before
                incident
              </Typography>
              <Typography variant="body2">
                Commit: {d.commit_sha || "Not supplied"} · Pipeline/build:{" "}
                {d.pipeline_id || "Not supplied"}
              </Typography>
            </Stack>
          ))
        ) : (
          <Empty text="No deployment changes found in the lookback window." />
        )}
      </Section>
      <Section title="Service dependencies">
        {q.data?.dependencies?.length ? (
          q.data.dependencies.map((d: Json) => (
            <Typography key={d.id} mb={1}>
              {d.direction}: {d.source} → {d.target} ({d.dependency_type})
            </Typography>
          ))
        ) : (
          <Empty text="No declared immediate service dependencies." />
        )}
      </Section>
    </>
  );
}
