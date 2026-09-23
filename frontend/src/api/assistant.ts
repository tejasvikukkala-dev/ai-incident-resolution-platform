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
export const assistantApi = {
  query: (question: string, incidentId?: string) =>
    request<Json>("POST", "/assistant/query", {
      question,
      incidentId: incidentId || null,
    }),
};
