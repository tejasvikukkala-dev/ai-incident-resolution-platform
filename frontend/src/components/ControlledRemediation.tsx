import { ExecutionDispatch } from "./ExecutionDispatch";
import { useQuery } from "@tanstack/react-query";
import { Alert, Typography, Stack } from "@mui/material";
import { remediationControlApi, type ControlledExecution } from "../api/remediationControl";
import { Section, Badge, ErrorBox, date } from "./Common";
export { ExecutionTarget } from "./ExecutionTarget";
import { ExecutionTarget } from "./ExecutionTarget";
export function ControlledRemediation({ incidentId }: { incidentId: string }) {
  const q = useQuery({ queryKey: ["controlled-executions", incidentId], queryFn: () => remediationControlApi.list(incidentId), refetchInterval: 5000 });
  return <Section title="Controlled remediation"><ErrorBox error={q.error} />
    {q.data?.length ? q.data.map(value => <Stack key={value.id} gap={2} mb={3}>
      <ExecutionTarget value={value} />
      {value.state === "APPROVED" && <ExecutionDispatch value={value} />}
      <Typography variant="subtitle2">Monitoring verification</Typography><pre style={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}>{JSON.stringify(value.verification || "Pending", null, 2)}</pre>
      <Typography variant="subtitle2">Rollback</Typography><pre style={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}>{JSON.stringify(value.rollbackResult || "Not performed", null, 2)}</pre>
    </Stack>) : <Typography color="text.secondary">No real execution requested. Simulated execution is the default.</Typography>}
  </Section>;
}
