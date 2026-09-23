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
export const alertsApi = {
  create: (data: Json) => request<Json>("POST", "/alerts", data),
  get: (id: string) => request<Json>("GET", `/alerts/${id}`),
};
