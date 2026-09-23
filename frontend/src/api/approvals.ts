import { request } from "./http";
import type {
  Json,
  Page,
  IncidentRow,
  Incident,
  Analysis,
  Approval,
  Runbook,
} from "./types";
export const approvalsApi = {
  pending: (page = 0) =>
    request<Page<Approval>>("GET", "/operations/approvals", undefined, {
      page,
      size: 20,
    }),
  decide: (id: string, decision: string, comments: string, confirmedBinding?: string) =>
    request<Json>("POST", `/approvals/${id}/${decision}`, { comments, confirmedBinding }),
};
