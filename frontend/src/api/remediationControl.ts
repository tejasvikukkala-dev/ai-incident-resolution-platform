import { request } from "./http";
export interface KubernetesSnapshot {
  context: string; endpoint: string; identity: string; namespace: string; deployment: string;
  uid: string; generation: number; replicas: number; availableReplicas: number;
  pods: { name: string; uid: string; ready: boolean }[];
}
export interface ControlledExecution {
  source?: string;
  approvalId?: string; boundPlanVersion?: number; dispatchRequestedAt?: string;
  id: string; state: string; environment: string; bindingHash: string; approvalExpiresAt: string;
  idempotencyKey: string; failureCode?: string; releaseSafe: boolean;
  command: { action: string; namespace: string; deployment: string; pod?: string; replicas?: number };
  approvedSnapshot: KubernetesSnapshot; preSnapshot?: KubernetesSnapshot; postSnapshot?: KubernetesSnapshot;
  policy: { decision: string; reasons: string[] }; verification?: unknown; rollbackResult?: unknown;
}
export interface ExecutionReview {
  approvalAllowed?: boolean; approvalRecorded?: boolean; approvalExpired?: boolean; renewalRequired?: boolean; bindingMatches?: boolean; bindingFailure?: string; executionReady?: boolean; readiness?: string; riskLevel?: string; planVersion?: number; dispatchRequested?: boolean;
  approvalPolicy?: { decision: string; reasons: string[] }; executionPolicy?: { decision: string; reasons: string[] };
  source?: string; confidenceApplicable?: boolean;
  mode: string; control?: ControlledExecution; criteria?: unknown; enabled?: boolean; rollback?: string;
  confidence?: number; supportingEvidence?: unknown; policy?: { decision: string; reasons: string[] };
}
export const remediationControlApi = {
  review: (id: string) => request<ExecutionReview>("GET", `/approvals/${id}/execution-review`),
  list: (id: string) => request<ControlledExecution[]>("GET", `/incidents/${id}/controlled-executions`),
  renew: (id: string, comments: string, confirmedBinding: string) => request("POST", `/approvals/${id}/renew`, { comments, confirmedBinding }),
  dispatch: (id: string, idempotencyKey: string, confirmedBinding: string, comments: string) => request("POST", `/controlled-executions/${id}/dispatch`, { idempotencyKey, confirmedBinding, comments }),
  stop: () => request<Record<string, unknown>>("POST", "/remediation-control/emergency-stop", { stopped: true }),
};
