import { useQuery } from "@tanstack/react-query";
import {
  Box,
  Paper,
  Typography,
  Stack,
  LinearProgress,
  Link,
} from "@mui/material";
import { Link as RouterLink } from "react-router-dom";
import { dashboardApi } from "../api/dashboard";
import {
  Badge,
  Confidence,
  PageTitle,
  Section,
  Loading,
  ErrorBox,
  Empty,
  date,
  human,
} from "../components/Common";
export default function Dashboard() {
  const q = useQuery({
    queryKey: ["dashboard"],
    queryFn: dashboardApi.get,
    refetchInterval: 30000,
  });
  if (q.isPending) return <Loading />;
  if (q.error) return <ErrorBox error={q.error} />;
  const d = q.data!;
  const cards = [
    ["Active incidents", d.activeIncidents],
    ["Critical incidents", d.criticalIncidents],
    ["Resolved today", d.resolvedToday],
    [
      "Mean time to resolve",
      d.mttrSeconds == null ? "—" : Math.round(d.mttrSeconds / 60) + " min",
    ],
    ["AI analyses completed", d.aiCompleted],
    ["Pending approvals", d.pendingApprovals],
    [
      "Remediation success",
      d.remediationSuccessRate == null
        ? "—"
        : d.remediationSuccessRate.toFixed(0) + "%",
    ],
    [
      "High-confidence analyses",
      (d.confidenceDistribution as any[]).find((x) => x.label === "HIGH")
        ?.count || 0,
    ],
  ];
  return (
    <>
      <PageTitle
        title="Operations overview"
        subtitle="Incident response, intelligence, and resolution at a glance."
      />
      <Box className="metric-grid">
        {cards.map(([title, value]) => (
          <Paper
            variant="outlined"
            key={title}
            sx={{
              p: 2.5,
              borderTop:
                title === "Critical incidents"
                  ? "3px solid #a8253d"
                  : undefined,
            }}
          >
            <Typography variant="body2" color="text.secondary">
              {title}
            </Typography>
            <Typography variant="h3" mt={1}>
              {value}
            </Typography>
          </Paper>
        ))}
      </Box>
      <Typography
        variant="caption"
        color="text.secondary"
        display="block"
        my={2}
      >
        {d.scope}
      </Typography>
      <Box className="three-grid">
        {[
          ["Incidents by severity", d.bySeverity],
          ["Incidents by status", d.byStatus],
          ["AI confidence distribution", d.confidenceDistribution],
        ].map(([title, items]) => (
          <Section title={title as string} key={title as string}>
            {!(items as any[]).length ? (
              <Empty />
            ) : (
              (items as any[]).map((x) => (
                <Box key={x.label} mb={1.5}>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2">{human(x.label)}</Typography>
                    <Typography variant="body2">{x.count}</Typography>
                  </Stack>
                  <LinearProgress
                    variant="determinate"
                    value={
                      (100 * Number(x.count)) /
                      Math.max(
                        1,
                        (items as any[]).reduce(
                          (n, x) => n + Number(x.count),
                          0,
                        ),
                      )
                    }
                    sx={{ height: 6, borderRadius: 1, mt: 0.5 }}
                  />
                </Box>
              ))
            )}
          </Section>
        ))}
      </Box>
      <Box className="two-grid">
        <Section title="Recent incidents">
          {!d.recentIncidents.length ? (
            <Empty />
          ) : (
            d.recentIncidents.map((i: any) => (
              <Stack
                key={i.id}
                direction="row"
                justifyContent="space-between"
                gap={2}
                className="list-row"
              >
                <Box>
                  <Link
                    component={RouterLink}
                    to={"/incidents/" + i.id}
                    fontWeight={700}
                  >
                    {i.incidentNumber}
                  </Link>
                  <Typography variant="body2">{i.title}</Typography>
                  <Typography variant="caption" color="text.secondary">
                    {date(i.detectedAt)}
                  </Typography>
                </Box>
                <Badge value={i.severity} />
              </Stack>
            ))
          )}
        </Section>
        <Section title="Recent AI analyses">
          {!d.recentAnalyses.length ? (
            <Empty text="No completed analyses yet." />
          ) : (
            d.recentAnalyses.map((a: any) => (
              <Box key={a.id} className="list-row">
                <Stack direction="row" justifyContent="space-between">
                  <Link
                    component={RouterLink}
                    to={"/incidents/" + a.incidentId}
                  >
                    {a.incidentNumber}
                  </Link>
                  <Confidence value={a.confidence} />
                </Stack>
                <Typography variant="body2" mt={1}>
                  {a.summary}
                </Typography>
              </Box>
            ))
          )}
        </Section>
      </Box>
    </>
  );
}
