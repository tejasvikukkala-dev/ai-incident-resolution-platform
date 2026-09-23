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
export const incidentsApi = {
  list: (filters: Record<string, unknown>) =>
    request<Page<IncidentRow>>(
      "GET",
      "/operations/incidents",
      undefined,
      filters,
    ),
  get: (id: string) => request<Incident>("GET", `/incidents/${id}`),
  status: (id: string, status: string) =>
    request<Incident>("PATCH", `/incidents/${id}/status`, { status }),
  assign: (id: string, team: string) =>
    request<Incident>("PATCH", `/incidents/${id}/assign`, { team }),
  similar: async (id: string) =>
    (await request<Json[]>("GET", `/incidents/${id}/similar`)).map((s) => ({
      ...s,
      incidentId: s.incident_id,
      incidentNumber: s.incident_number,
      similarityScore: s.similarity_score,
      rootCause: s.root_cause,
      successfulRemediation: s.successful_remediation,
      resolvedAt: s.resolved_at,
      resolution: s.resolution,
      simulated: s.simulated,
    })),
};
