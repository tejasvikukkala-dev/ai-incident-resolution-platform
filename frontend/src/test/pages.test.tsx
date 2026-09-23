import { remediationControlApi } from "../api/remediationControl";
import { observabilityApi } from "../api/observability";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { vi, it, expect, beforeEach } from "vitest";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import Dashboard from "../pages/Dashboard";
import Incidents from "../pages/Incidents";
import IncidentDetails from "../pages/IncidentDetails";
import Approvals from "../pages/Approvals";
import { dashboardApi } from "../api/dashboard";
import { incidentsApi } from "../api/incidents";
import { analysisApi } from "../api/analysis";
import { remediationApi } from "../api/remediation";
import { approvalsApi } from "../api/approvals";
vi.mock("../api/observability");
vi.mock("../api/remediationControl");
vi.mock("../auth", () => ({ useCan: () => true }));
vi.mock("../api/dashboard");
vi.mock("../api/incidents");
vi.mock("../api/analysis");
vi.mock("../api/remediation");
vi.mock("../api/approvals");
const row = {
  id: "one",
  incidentNumber: "INC-42",
  title: "Consumer capacity issue",
  severity: "HIGH",
  status: "OPEN",
  service: "orders",
  environment: "dev",
  detectedAt: "2026-09-11T12:00:00Z",
};
function view(el: React.ReactNode, path = "/") {
  return render(
    <QueryClientProvider
      client={
        new QueryClient({
          defaultOptions: {
            queries: { retry: false },
            mutations: { retry: false },
          },
        })
      }
    >
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="*" element={el} />
          <Route path="/incidents/:id" element={el} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(remediationControlApi.list).mockResolvedValue([]);
  vi.mocked(remediationControlApi.review).mockResolvedValue({ mode: "SIMULATED" });
  vi.mocked(observabilityApi.context).mockResolvedValue({
    operationalEvidence: [],
    recentDeploymentChanges: [],
    dependencies: [],
  });
  vi.mocked(incidentsApi.get).mockResolvedValue({
    ...row,
    service: { id: "s", name: "orders" },
    alerts: [],
    timeline: [],
  });
  vi.mocked(analysisApi.list).mockResolvedValue([]);
  vi.mocked(analysisApi.postmortems).mockResolvedValue([]);
  vi.mocked(incidentsApi.similar).mockResolvedValue([]);
  vi.mocked(remediationApi.list).mockResolvedValue([]);
  vi.mocked(remediationApi.executions).mockResolvedValue([]);
});
it("renders dashboard metrics", async () => {
  vi.mocked(dashboardApi.get).mockResolvedValue({
    activeIncidents: 3,
    criticalIncidents: 1,
    resolvedToday: 2,
    aiCompleted: 2,
    pendingApprovals: 1,
    confidenceDistribution: [],
    bySeverity: [],
    byStatus: [],
    recentIncidents: [],
    recentAnalyses: [],
  });
  view(<Dashboard />);
  expect(await screen.findByText("Operations overview")).toBeInTheDocument();
  expect(screen.getByText("Active incidents")).toBeInTheDocument();
});
it("renders and filters incident list", async () => {
  vi.mocked(incidentsApi.list).mockResolvedValue({
    content: [row],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  });
  view(<Incidents />);
  expect(await screen.findByText("INC-42")).toBeInTheDocument();
  expect(screen.getByText("Consumer capacity issue")).toBeInTheDocument();
});
it("shows incident evidence sections", async () => {
  view(<IncidentDetails />, "/incidents/one");
  expect(await screen.findByText("Incident summary")).toBeInTheDocument();
  expect(screen.getByText("Linked alerts")).toBeInTheDocument();
  expect(screen.getByText("Similar historical incidents")).toBeInTheDocument();
});
it("submits an AI analysis request", async () => {
  vi.mocked(analysisApi.run).mockResolvedValue({
    id: "job",
    status: "PENDING",
  });
  view(<IncidentDetails />, "/incidents/one");
  fireEvent.click(
    await screen.findByRole("button", { name: "Run AI Analysis" }),
  );
  await waitFor(() => expect(analysisApi.run).toHaveBeenCalledWith("one"));
});
it("blocks another analysis while one is running", async () => {
  vi.mocked(analysisApi.list).mockResolvedValue([
    { id: "job", status: "RUNNING" },
  ]);
  view(<IncidentDetails />, "/incidents/one");
  expect(
    await screen.findByRole("button", { name: "Run AI Analysis" }),
  ).toBeDisabled();
});
it("requires comments and confirmation for high-risk approval", async () => {
  vi.mocked(approvalsApi.pending).mockResolvedValue({
    content: [
      {
        id: "approval",
        incidentId: "one",
        incidentNumber: "INC-42",
        title: "Scale consumers",
        riskLevel: "HIGH",
        reason: "Capacity",
        requestedAt: row.detectedAt,
        steps: [],
      },
    ],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  });
  vi.mocked(approvalsApi.decide).mockResolvedValue({});
  view(<Approvals />);
  fireEvent.click(await screen.findByRole("button", { name: "Approve" }));
  const confirm = screen.getByRole("button", { name: "Confirm approval" });
  expect(confirm).toBeDisabled();
  fireEvent.change(screen.getByLabelText("Decision comments"), {
    target: { value: "Reviewed parameters and rollback" },
  });
  await waitFor(() => expect(confirm).toBeEnabled());
  fireEvent.click(confirm);
  await waitFor(() =>
    expect(approvalsApi.decide).toHaveBeenCalledWith(
      "approval",
      "approve",
      "Reviewed parameters and rollback",
      undefined,
    ),
  );
});
it("shows API failures", async () => {
  vi.mocked(dashboardApi.get).mockRejectedValue(
    new Error("Backend unavailable"),
  );
  view(<Dashboard />);
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Backend unavailable",
  );
});
it("shows observed evidence and correlated changes", async () => {
  vi.mocked(observabilityApi.context).mockResolvedValue({
    operationalEvidence: [
      {
        metric: "http-error-rate",
        value: 0.25,
        unit: "ratio",
        threshold: 0.01,
        status: "BREACHED",
        source: "prometheus",
        observedAt: "2026-09-15T12:00:00Z",
      },
    ],
    recentDeploymentChanges: [
      {
        id: "d",
        service: "orders",
        version: "release-5",
        status: "SUCCEEDED",
        deployed_at: "2026-09-15T11:52:00Z",
        seconds_before_incident: 480,
        commit_sha: "abc1234",
        pipeline_id: "build-5",
      },
    ],
    dependencies: [
      {
        id: "dep",
        source: "orders",
        target: "inventory",
        direction: "DOWNSTREAM",
        dependency_type: "HTTP",
      },
    ],
  });
  view(<IncidentDetails />, "/incidents/one");
  expect(await screen.findByText("http-error-rate")).toBeInTheDocument();
  expect(screen.getByText(/release-5/)).toBeInTheDocument();
  expect(screen.getByText(/DOWNSTREAM: orders/)).toBeInTheDocument();
});
it("does not display missing metrics as zero or passed", async () => {
  vi.mocked(observabilityApi.context).mockResolvedValue({
    operationalEvidence: [
      {
        metric: "missing-lag",
        value: null,
        unit: "records",
        threshold: 1000,
        status: "INSUFFICIENT_DATA",
        source: "prometheus",
      },
    ],
    recentDeploymentChanges: [],
    dependencies: [],
  });
  view(<IncidentDetails />, "/incidents/one");
  expect(await screen.findByText("INSUFFICIENT DATA")).toBeInTheDocument();
  expect(screen.getByText("Unavailable records")).toBeInTheDocument();
});
