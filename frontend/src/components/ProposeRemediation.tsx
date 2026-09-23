import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Button,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  MenuItem,
  Stack,
  Alert,
} from "@mui/material";
import { remediationApi } from "../api/remediation";
import { ErrorBox } from "./Common";
const fields: Record<string, string[]> = {
  RESTART_POD: ["namespace", "pod"],
  SCALE_DEPLOYMENT: ["namespace", "deployment", "replicas"],
  ROLLBACK_DEPLOYMENT: ["namespace", "deployment", "revision"],
  RESTART_SERVICE: ["service"],
  CLEAR_CACHE: ["cache"],
  RESTART_CONSUMER: ["consumer"],
  NO_ACTION: [],
};
export default function ProposeRemediation({ id }: { id: string }) {
  const [open, setOpen] = useState(false),
    [action, setAction] = useState("NO_ACTION"),
    [risk, setRisk] = useState("LOW"),
    [params, setParams] = useState<Record<string, string>>({}),
    [title, setTitle] = useState(""),
    [expected, setExpected] = useState("");
  const client = useQueryClient();
  const m = useMutation({
    mutationFn: () =>
      remediationApi.propose(id, {
        title,
        description: "Operator-reviewed proposal from incident dashboard",
        riskLevel: risk,
        expectedResult: expected,
        steps: [
          {
            actionType: action,
            target:
              params.deployment || params.pod || params.service || "incident",
            parameters: params,
            rollback: { actionType: "NO_ACTION", parameters: {} },
            timeoutSeconds: 60,
          },
        ],
      }),
    onSuccess: () => {
      setOpen(false);
      client.invalidateQueries();
    },
  });
  return (
    <>
      <Button variant="contained" onClick={() => setOpen(true)}>
        Propose remediation
      </Button>
      <Dialog
        open={open}
        onClose={() => !m.isPending && setOpen(false)}
        fullWidth
      >
        <DialogTitle>Propose safe remediation</DialogTitle>
        <DialogContent>
          <Stack gap={2} mt={1}>
            <Alert severity="info">
              All proposals require human approval. Execution is simulated.
              Rollback is NO_ACTION for this dry-run proposal.
            </Alert>
            <TextField
              label="Plan title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              inputProps={{ maxLength: 200 }}
            />
            <TextField
              select
              id="remediation-action"
              label="Action"
              value={action}
              onChange={(e) => {
                setAction(e.target.value);
                setParams({});
              }}
            >
              {Object.keys(fields).map((v) => (
                <MenuItem key={v} value={v}>
                  {v}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select
              id="remediation-risk"
              label="Risk"
              value={risk}
              onChange={(e) => setRisk(e.target.value)}
            >
              {["LOW", "MEDIUM", "HIGH", "CRITICAL"].map((v) => (
                <MenuItem key={v} value={v}>
                  {v}
                </MenuItem>
              ))}
            </TextField>
            {fields[action].map((k) => (
              <TextField
                key={k}
                label={k}
                value={params[k] || ""}
                onChange={(e) => setParams({ ...params, [k]: e.target.value })}
              />
            ))}
            <TextField
              label="Expected result"
              multiline
              value={expected}
              onChange={(e) => setExpected(e.target.value)}
            />
            <ErrorBox error={m.error} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button disabled={m.isPending} onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            disabled={
              m.isPending ||
              !title.trim() ||
              !expected.trim() ||
              fields[action].some((k) => !params[k]?.trim())
            }
            onClick={() => m.mutate()}
          >
            Submit for approval
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
