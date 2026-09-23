import { Alert, Typography, Stack } from "@mui/material";
import type { ControlledExecution } from "../api/remediationControl";
import { Badge, date } from "./Common";
export function ExecutionTarget({ value }: { value: ControlledExecution }) {
  const s = value.postSnapshot || value.preSnapshot || value.approvedSnapshot;
  return <Stack gap={1}>
    {value.source === "OPERATOR_INITIATED_LOCAL_TEST" && <Alert severity="info">OPERATOR_INITIATED_LOCAL_TEST — operator-authored subsystem test. AI confidence is not applicable; human approval and every execution safeguard remain required.</Alert>}
    <Alert severity="warning">REAL KUBERNETES EXECUTION · {value.environment}</Alert>
    <Typography>Action: {value.command.action} · Namespace: {value.command.namespace} · Workload: {value.command.deployment}</Typography>
    <Typography>Cluster: {s.context} · {s.endpoint}</Typography>
    <Typography>Identity: {s.identity}</Typography>
    <Typography>Replicas: {s.replicas} → {value.command.replicas ?? "unchanged"} · Available: {s.availableReplicas}</Typography>
    {value.command.pod && <Typography>Approved pod: {value.command.pod}</Typography>}
    <Typography>Blast radius: one allowlisted workload. Deployment UID: {s.uid}; revision {s.generation}.</Typography>
    <Typography>Pod readiness: {s.pods.map(p => `${p.name}: ${p.ready ? "Ready" : "Not ready"}`).join(", ") || "No owned pods"}</Typography>
    <Typography>Approval expires: {date(value.approvalExpiresAt)}</Typography>
    <Typography>Idempotency key: {value.idempotencyKey}</Typography>
    <Stack direction="row" gap={1}><Badge value={value.state} /><Badge value={value.policy.decision} /></Stack>
    <Typography>{value.policy.reasons.join(" · ")}</Typography>
    {value.failureCode && <Alert severity="error">{value.failureCode}</Alert>}
    {!value.releaseSafe && <Alert severity="warning">This workload is fenced against another remediation. An uncertain or failed operation requires operator reconciliation.</Alert>}
  </Stack>;
}
