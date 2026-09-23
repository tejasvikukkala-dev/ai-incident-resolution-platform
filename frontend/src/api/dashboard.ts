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
export const dashboardApi = {
  get: () => request<Json>("GET", "/operations/dashboard"),
};
