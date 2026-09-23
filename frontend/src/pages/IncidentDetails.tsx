import { ControlledRemediation } from "../components/ControlledRemediation";
import OperationalEvidence, {
  VerificationEvidence,
} from "../components/OperationalEvidence";
import { useParams, Link } from "react-router-dom";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Button,
  Typography,
  Stack,
  Alert,
  Table,
  TableHead,
  TableBody,
  TableRow,
  TableCell,
  TableContainer,
} from "@mui/material";
import { incidentsApi } from "../api/incidents";
import { analysisApi } from "../api/analysis";
import { remediationApi } from "../api/remediation";
import { runbooksApi } from "../api/runbooks";
import { useCan } from "../auth";
import {
  PageTitle,
  Section,
  Badge,
  Confidence,
  Loading,
  ErrorBox,
  Empty,
  JsonView,
  DocumentView,
  date,
  human,
} from "../components/Common";
import { ApprovalDecision } from "../components/ApprovalDecision";
import ProposeRemediation from "../components/ProposeRemediation";
export default function IncidentDetails() {
  const { id = "" } = useParams(),
    client = useQueryClient(),
    can = useCan("ADMIN", "SRE");
  const q = useQuery({
    queryKey: ["incident", id],
    queryFn: () => incidentsApi.get(id),
    refetchInterval: 5000,
  });
  const a = useQuery({
    queryKey: ["analysis", id],
    queryFn: () => analysisApi.list(id),
    refetchInterval: 5000,
  });
  const plans = useQuery({
    queryKey: ["remediations", id],
    queryFn: () => remediationApi.list(id),
    refetchInterval: 5000,
  });
  const executions = useQuery({
    queryKey: ["executions", id],
    queryFn: () => remediationApi.executions(id),
    refetchInterval: 5000,
  });
  const similar = useQuery({
    queryKey: ["similar", id],
    queryFn: () => incidentsApi.similar(id),
    staleTime: 60000,
    retry: false,
  });
  const docs = useQuery({
    queryKey: ["postmortems", id],
    queryFn: () => analysisApi.postmortems(id),
  });
  const run = useMutation({
    mutationFn: () => analysisApi.run(id),
    onSuccess: () => client.invalidateQueries(),
  });
  const post = useMutation({
    mutationFn: () => analysisApi.postmortem(id),
    onSuccess: () =>
      client.invalidateQueries({ queryKey: ["postmortems", id] }),
  });
  const investigate = useMutation({
    mutationFn: () => incidentsApi.status(id, "INVESTIGATING"),
    onSuccess: () => client.invalidateQueries(),
  });
  const book = useMutation({ mutationFn: () => runbooksApi.generate(id) });
  if (q.isPending) return <Loading />;
  if (q.error) return <ErrorBox error={q.error} />;
  const i = q.data!,
    jobs = a.data || [],
    latest = jobs[0],
    report = jobs.find((j) => j.report)?.report,
    busy =
      run.isPending ||
      jobs.some((j) => ["PENDING", "RUNNING"].includes(j.status)) ||
      i.status === "AI_ANALYZING";
  return (
    <>
      <PageTitle
        title={i.incidentNumber}
        subtitle={i.title}
        action={<Badge value={i.status} />}
      />
      <ErrorBox error={investigate.error} />
      <Section
        title="Incident summary"
        action={
          can &&
          i.status === "FAILED" && (
            <Button
              disabled={investigate.isPending}
              onClick={() => investigate.mutate()}
            >
              Return to investigation
            </Button>
          )
        }
      >
        <div className="three-grid">
          {[
            ["Severity", <Badge value={i.severity} />],
            ["Service", i.service?.name],
            ["Environment", i.environment],
            ["Detected", date(i.detectedAt)],
            ["Resolved", date(i.resolvedAt)],
            ["Assigned to", i.assignedTeam || i.assignedUserId || "Unassigned"],
          ].map(([k, v]) => (
            <div key={String(k)}>
              <Typography variant="overline" color="text.secondary">
                {k}
              </Typography>
              <div>{v}</div>
            </div>
          ))}
        </div>
        <Typography mt={2}>
          {i.description || "No additional description."}
        </Typography>
      </Section>
      <Section title="Linked alerts">
        <TableContainer>
          <Table size="small">
            <TableHead>
              <TableRow>
                {[
                  "Source",
                  "Message",
                  "Severity",
                  "Detected",
                  "Host / pod",
                  "Metric",
                ].map((c) => (
                  <TableCell key={c}>{c}</TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {i.alerts.map((x) => (
                <TableRow key={x.id}>
                  <TableCell>{x.source}</TableCell>
                  <TableCell>{x.message}</TableCell>
                  <TableCell>
                    <Badge value={x.severity} />
                  </TableCell>
                  <TableCell>{date(x.detectedAt)}</TableCell>
                  <TableCell>{x.host || x.pod || "—"}</TableCell>
                  <TableCell>
                    {x.metricName || "—"} {x.metricValue}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Section>
      <Section
        title={i.source === "OPERATOR_INITIATED_LOCAL_TEST" ? "OPERATOR_INITIATED_LOCAL_TEST — no AI recommendation" : "AI root cause analysis"}
        action={
          can && i.source !== "OPERATOR_INITIATED_LOCAL_TEST" && (
            <Button
              variant="contained"
              disabled={
                busy ||
                !["OPEN", "INVESTIGATING", "ROOT_CAUSE_IDENTIFIED"].includes(
                  i.status,
                )
              }
              onClick={() => run.mutate()}
            >
              Run AI Analysis
            </Button>
          )
        }
      >
        <ErrorBox error={a.error || run.error} />
        {busy && <Loading label="AI analysis is in progress…" />}
        {latest?.status === "FAILED" && (
          <Alert severity="error">
            Analysis failed. Review diagnostics and return the incident to
            INVESTIGATING before retrying.
            <JsonView value={latest.diagnostics} />
          </Alert>
        )}
        {report ? (
          <>
            <Confidence value={report.confidenceScore} />
            <Typography mt={2}>{report.summary}</Typography>
            <Typography variant="subtitle2" mt={2}>
              Probable root cause — hypothesis
            </Typography>
            <Typography>{report.probableRootCause}</Typography>
            <Typography variant="subtitle2" mt={2}>
              Supporting evidence
            </Typography>
            <DocumentView
              value={report.supportingEvidence.map((ref) => ({
                reference: ref,
                evidence: ref.startsWith("alert:")
                  ? i.alerts.find((a) => "alert:" + a.id === ref)?.message
                  : report.evidenceContext?.evidenceCatalog?.[ref] ||
                    "Stored incident context",
              }))}
            />
            <Typography variant="subtitle2">
              Additional data required
            </Typography>
            <DocumentView
              value={report.structuredResult?.additionalDataRequired || []}
            />
            <Typography variant="subtitle2">
              Recommended actions — advisory only
            </Typography>
            <DocumentView value={report.recommendedActions} />
            <details>
              <summary>RCA operational evidence snapshot</summary>
              <DocumentView
                value={
                  report.evidenceContext?.currentIncidentEvidence
                    ?.operationalContext
                }
              />
            </details>
          </>
        ) : (
          !busy && <Empty text="No completed AI analysis yet." />
        )}
      </Section>
      <OperationalEvidence id={id} />
      <Section title="Similar historical incidents">
        <Alert severity="info" sx={{ mb: 2 }}>
          Historical context supports investigation. It is not evidence that the
          current root cause is identical.
        </Alert>
        <ErrorBox error={similar.error} />
        {similar.isPending ? (
          <Loading label="Searching incident memory…" />
        ) : similar.data?.length ? (
          similar.data.map((s, index) => (
            <div className="history-row" key={s.incidentId || index}>
              <Link to={"/incidents/" + s.incidentId}>{s.incidentNumber}</Link>
              <Typography>
                {Math.round((s.similarityScore ?? 0) * 100)}% similarity ·{" "}
                {date(s.resolvedAt)}
              </Typography>
              <Typography>Root cause: {s.rootCause}</Typography>
              <Typography>Resolution: {s.resolution}</Typography>
              <JsonView value={s.successfulRemediation} />
            </div>
          ))
        ) : (
          <Empty text="No historical incidents meet the similarity threshold." />
        )}
      </Section>
      <Section
        title="Remediation"
        action={
          can &&
          i.status === "ROOT_CAUSE_IDENTIFIED" && <ProposeRemediation id={id} />
        }
      >
        <ErrorBox error={plans.error} />
        {plans.data?.length ? (
          plans.data.map((p) => (
            <div className="history-row" key={p.id}>
              <Stack direction="row" gap={2}>
                <Typography fontWeight={700}>{p.title}</Typography>
                <Badge value={p.riskLevel} />
                <Badge value={p.status} />
              </Stack>
              <Typography mt={1}>
                Expected result: {p.expectedResult}
              </Typography>
              <JsonView value={p.steps} />
              {p.approvalStatus === "PENDING" && (
                <ApprovalDecision
                  approval={{
                    id: p.approvalId,
                    incidentId: id,
                    incidentNumber: i.incidentNumber,
                    title: p.title,
                    riskLevel: p.riskLevel,
                    reason: p.description,
                    confidence: report?.confidenceScore,
                    requestedAt: "",
                    steps: p.steps,
                  }}
                />
              )}
            </div>
          ))
        ) : (
          <Empty text="No remediation plans proposed." />
        )}
      </Section>
      <ControlledRemediation incidentId={id} />
      <Section title="Verification">
        <ErrorBox error={executions.error} />
        {executions.data?.length ? (
          executions.data.map((e) => (
            <div key={e.id}>
              <Stack direction="row" gap={2}>
                <Badge value={e.status} />
                <Badge value={e.verificationStatus} />
                <Typography>
                  {e.executorType} · {date(e.completedAt)}
                </Typography>
              </Stack>
              <VerificationEvidence value={e.verificationDetails} />
            </div>
          ))
        ) : (
          <Empty text="Verification starts after an approved remediation executes." />
        )}
      </Section>
      <Section title="Timeline">
        {[...i.timeline]
          .sort((x, y) => x.createdAt.localeCompare(y.createdAt))
          .map((t) => (
            <div className="timeline-entry" key={t.id}>
              <Typography variant="caption" color="text.secondary">
                {date(t.createdAt)}
              </Typography>
              <Typography fontWeight={600}>{human(t.entryType)}</Typography>
              <Typography variant="body2" color="text.secondary">
                {t.payload?.actor} ·{" "}
                {t.payload?.detail?.reason || t.newState || "Recorded event"}
              </Typography>
              <details>
                <summary>Event details</summary>
                <JsonView value={t.payload} />
              </details>
            </div>
          ))}
      </Section>
      {["RESOLVED", "CLOSED"].includes(i.status) && (
        <Section
          title="Postmortem and runbook"
          action={
            can && (
              <Stack direction="row" gap={1}>
                <Button disabled={post.isPending} onClick={() => post.mutate()}>
                  Generate Postmortem
                </Button>
                <Button disabled={book.isPending} onClick={() => book.mutate()}>
                  Generate draft runbook
                </Button>
              </Stack>
            )
          }
        >
          <ErrorBox error={post.error || book.error || docs.error} />
          {(post.isPending || book.isPending) && (
            <Loading label="Generating grounded document…" />
          )}
          {book.isSuccess && (
            <Alert severity="success">
              Draft created. Review it on the Runbooks page.
            </Alert>
          )}
          {docs.data?.map((d) => (
            <DocumentView key={d.id} value={d.content} />
          ))}
        </Section>
      )}
    </>
  );
}
