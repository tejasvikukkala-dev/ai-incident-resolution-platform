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
export const auditApi = {
  list: (filters: Record<string, unknown>) =>
    request<Page<Json>>("GET", "/operations/audit", undefined, filters),
};
