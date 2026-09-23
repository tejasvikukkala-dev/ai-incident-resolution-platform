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
export const analysisApi = {
  list: (id: string) => request<Analysis[]>("GET", `/incidents/${id}/analysis`),
  run: (id: string) => request<Analysis>("POST", `/incidents/${id}/analysis`),
  postmortems: (id: string) =>
    request<Json[]>("GET", `/incidents/${id}/postmortem`),
  postmortem: (id: string) =>
    request<Json>("POST", `/incidents/${id}/postmortem`),
};
