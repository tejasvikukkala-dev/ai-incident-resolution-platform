import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Alert, Button, Checkbox, FormControlLabel, Stack, TextField, Typography } from "@mui/material";
import { remediationControlApi, type ControlledExecution } from "../api/remediationControl";
import { ErrorBox } from "./Common";
import { ApprovalDecision } from "./ApprovalDecision";
import { useCan } from "../auth";
export function ExecutionDispatch({ value }: { value: ControlledExecution }) {
  const can = useCan("ADMIN"), qc = useQueryClient();
  const [confirmed, setConfirmed] = useState(false), [comments, setComments] = useState("");
  const q = useQuery({ queryKey: ["execution-review", value.approvalId], queryFn: () => remediationControlApi.review(value.approvalId!), enabled: !!value.approvalId, refetchInterval: 5000 });
  const m = useMutation({mutationFn: () => remediationControlApi.dispatch(value.id, value.idempotencyKey, q.data!.control!.bindingHash, comments), onSuccess: () => {setConfirmed(false); qc.invalidateQueries();}});
  if (!value.approvalId) return null;
  return <Stack gap={1}>
    <Typography variant="subtitle1">Review → Approve → Ready for Execution → Execute</Typography>
    <Alert severity="info">Approval is recorded separately. No real operation is queued until an administrator explicitly selects Execute.</Alert>
    <ErrorBox error={q.error || m.error} />
    <Typography>{q.data?.executionReady ? "Ready for Execution" : "Approved — execution blocked or awaiting revalidation"}</Typography>
    <Typography>{q.data?.executionPolicy?.reasons.join(" · ") || q.data?.bindingFailure}</Typography>
    {q.data?.renewalRequired && <ApprovalDecision approval={{id: value.approvalId, riskLevel: q.data.riskLevel || "HIGH"}} />}
    {value.dispatchRequestedAt ? <Alert severity="warning">Execution was explicitly dispatched. No additional operation can be requested with this plan.</Alert> : <>
      <TextField label="Execution comments" value={comments} onChange={e => setComments(e.target.value)} />
      <FormControlLabel control={<Checkbox checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />} label="Execute this exact approved Kubernetes action now, with monitoring verification and rollback." />
      <Button variant="contained" color="warning" disabled={!can || !confirmed || !comments.trim() || q.isFetching || q.isError || q.data?.executionReady !== true || m.isPending} onClick={() => m.mutate()}>Execute</Button>
    </>}
  </Stack>;
}
