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
export const runbooksApi = {
  list: (filters: Record<string, unknown>) =>
    request<Page<Runbook>>("GET", "/operations/runbooks", undefined, filters),
  generate: (id: string) => request<Json>("POST", `/incidents/${id}/runbooks`),
  approve: (id: string) => request<Json>("POST", `/runbooks/${id}/approve`),
  reject: (id: string, comments: string) =>
    request<Json>("POST", `/runbooks/${id}/reject`, { comments }),
};
