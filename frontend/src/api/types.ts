export type Json = Record<string, any>;
export type Page<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};
export type Session = { username: string; roles: string[] };
export type IncidentRow = {
  source?: string;
  id: string;
  incidentNumber: string;
  title: string;
  severity: string;
  status: string;
  service: string;
  environment: string;
  detectedAt: string;
  resolvedAt?: string;
  assignedTo?: string;
  confidence?: number;
};
export type Incident = Omit<IncidentRow, "service"> & {
  description?: string;
  service: { id: string; name: string };
  assignedTeam?: string;
  assignedUserId?: string;
  alerts: Json[];
  timeline: Json[];
};
export type Analysis = {
  id: string;
  status: string;
  report?: {
    summary: string;
    probableRootCause: string;
    confidenceScore: number;
    supportingEvidence: string[];
    recommendedActions: Json[];
    structuredResult: Json;
    evidenceContext: Json;
  };
  diagnostics?: Json;
};
export type Approval = {
  source?: string;
  id: string;
  incidentId: string;
  incidentNumber: string;
  title: string;
  riskLevel: string;
  reason: string;
  confidence?: number;
  requestedAt: string;
  steps: Json[];
};
export type Runbook = {
  id: string;
  incidentId: string;
  title: string;
  service: string;
  status: string;
  generatedBy: string;
  createdAt: string;
  updatedAt: string;
  content: Json;
  reviewComments?: string;
};
