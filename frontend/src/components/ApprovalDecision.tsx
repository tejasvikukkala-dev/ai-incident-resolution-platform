import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Button,
  Checkbox,
  FormControlLabel,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Alert,
  Stack,
} from "@mui/material";
import { remediationControlApi } from "../api/remediationControl";
import { ExecutionTarget } from "./ExecutionTarget";
import { approvalsApi } from "../api/approvals";
import { ErrorBox } from "./Common";
import { useCan } from "../auth";
export function ApprovalDecision({
  approval,
}: {
  approval: { id: string; riskLevel: string; [key: string]: unknown };
}) {
  const { id, riskLevel: risk } = approval;
  const can = useCan("ADMIN", "APPROVER");
  const [decision, setDecision] = useState<string | null>(null);
  const [comments, setComments] = useState("");
  const qc = useQueryClient();
  const [confirmed, setConfirmed] = useState(false);
  const review = useQuery({ queryKey: ["execution-review", id], queryFn: () => remediationControlApi.review(id), enabled: !!decision, staleTime: 0 });
  const real = review.data?.mode === "REAL_KUBERNETES_EXECUTION";
  const mutation = useMutation({
    mutationFn: () => approvalsApi.decide(id, decision!, comments, real && confirmed ? review.data?.control?.bindingHash : undefined),
    onSuccess: () => {
      setDecision(null);
      setComments("");
      setConfirmed(false);
      qc.invalidateQueries();
    },
  });
  const renewal = useMutation({mutationFn: () => remediationControlApi.renew(id, comments, review.data!.control!.bindingHash), onSuccess: async () => {setConfirmed(false); await qc.invalidateQueries();}});
  if (!can)
    return (
      <Alert severity="info">An approver role is required to decide.</Alert>
    );
  return (
    <>
      <Stack direction="row" gap={1}>
        <Button
          size="small"
          variant="contained"
          onClick={() => { setConfirmed(false); setDecision("approve"); }}
        >
          Approve
        </Button>
        <Button
          size="small"
          color="error"
          onClick={() => setDecision("reject")}
        >
          Reject
        </Button>
      </Stack>
      <Dialog
        open={!!decision}
        onClose={() => !mutation.isPending && setDecision(null)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>
          {decision === "approve" ? "Confirm approval" : "Reject remediation"}
        </DialogTitle>
        <DialogContent>
          {["HIGH", "CRITICAL"].includes(risk) && decision === "approve" && (
            <Alert severity="warning" sx={{ mb: 2 }}>
              This is a {risk} risk action. Review the parameters, evidence, and
              rollback before confirming.
            </Alert>
          )}
          <ErrorBox error={review.error} />
          {review.isPending && <Alert severity="info">Loading execution safety review…</Alert>}
          {review.data?.mode === "SIMULATED" && <Alert severity="info" sx={{ mb: 2 }}>SIMULATED: approval authorizes a dry run only.</Alert>}
          {real && review.data?.control && <Stack gap={2} mb={2}>
            <ExecutionTarget value={review.data.control} />
            {review.data.source === "OPERATOR_INITIATED_LOCAL_TEST" ? <Alert severity="info">Operator-authored local test; no AI recommendation or confidence is used.</Alert> : <Alert severity="info">AI confidence: {review.data.confidence == null ? "Unavailable" : `${Math.round(review.data.confidence * 100)}%`}. Confidence does not authorize execution.</Alert>}
            <pre style={{whiteSpace: "pre-wrap"}}>{typeof review.data.supportingEvidence === "string" ? review.data.supportingEvidence : JSON.stringify(review.data.supportingEvidence || "No supporting evidence supplied")}</pre>
            <Alert severity="info">Approval records consent only; it never queues or executes real remediation.</Alert>
            <Alert severity={review.data.enabled ? "warning" : "info"}>{review.data.enabled ? "Real execution is enabled. Execution requires a separate explicit dispatch." : "Kill switch is active. Real execution is blocked."}</Alert>
            {review.data.renewalRequired && <Alert severity="warning">This approval binding needs renewal. Review the unchanged plan and enter comments before renewing.</Alert>}
            {review.data.bindingFailure && <Alert severity="error">{review.data.bindingFailure}</Alert>}
            {review.data.renewalRequired && <Button disabled={!comments.trim() || renewal.isPending || review.data.bindingMatches !== true} onClick={() => renewal.mutate()}>Renew approval binding</Button>}
            <ErrorBox error={renewal.error} />
            <Alert severity="info">{review.data.rollback}</Alert>
            <pre style={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}>{JSON.stringify(review.data.criteria, null, 2)}</pre>
            <FormControlLabel control={<Checkbox checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />} label="I explicitly approve this real action, target revision, blast radius, and rollback plan." />
          </Stack>}
          <TextField
            autoFocus
            fullWidth
            multiline
            minRows={3}
            label="Decision comments"
            value={comments}
            onChange={(e) => setComments(e.target.value)}
          />
          <ErrorBox error={mutation.error} />
        </DialogContent>
        <DialogActions>
          <Button
            onClick={() => setDecision(null)}
            disabled={mutation.isPending}
          >
            Cancel
          </Button>
          <Button
            variant="contained"
            disabled={!comments.trim() || mutation.isPending || (decision === "approve" && (review.isPending || review.isError || !review.data || (real && (!confirmed || review.data.approvalAllowed !== true || review.data.renewalRequired))))}
            onClick={() => mutation.mutate()}
          >
            {mutation.isPending
              ? "Saving…"
              : decision === "approve"
                ? "Confirm approval"
                : "Confirm rejection"}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
