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
export const remediationApi = {
  list: (id: string) => request<Json[]>("GET", `/incidents/${id}/remediations`),
  propose: (id: string, data: Json) =>
    request<Json>("POST", `/incidents/${id}/remediations`, data),
  executions: (id: string) =>
    request<Json[]>("GET", `/incidents/${id}/executions`),
};
