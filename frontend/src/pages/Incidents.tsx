import { useState } from "react";
import { useQuery, keepPreviousData } from "@tanstack/react-query";
import {
  Paper,
  Stack,
  TextField,
  MenuItem,
  TableContainer,
  Table,
  TableHead,
  TableBody,
  TableRow,
  TableCell,
  Link,
  TableSortLabel,
} from "@mui/material";
import { Link as RouterLink } from "react-router-dom";
import { incidentsApi } from "../api/incidents";
import {
  Badge,
  Confidence,
  PageTitle,
  Loading,
  ErrorBox,
  Empty,
  Pager,
  date,
} from "../components/Common";
export const statuses = [
  "OPEN",
  "INVESTIGATING",
  "AI_ANALYZING",
  "ROOT_CAUSE_IDENTIFIED",
  "AWAITING_APPROVAL",
  "REMEDIATING",
  "VERIFYING",
  "RESOLVED",
  "FAILED",
  "CLOSED",
];
export default function Incidents({ active = false }: { active?: boolean }) {
  const [filter, setFilter] = useState({
    search: "",
    severity: "",
    status: "",
    environment: "",
    page: 0,
    sort: "detectedAt",
    direction: "desc",
  });
  const q = useQuery({
    queryKey: ["incidents", active, filter],
    queryFn: () => incidentsApi.list({ ...filter, active }),
    placeholderData: keepPreviousData,
    refetchInterval: 10000,
  });
  const change = (key: string, value: string) =>
    setFilter((f) => ({ ...f, [key]: value, page: 0 }));
  return (
    <>
      <PageTitle
        title={active ? "Active incidents" : "All incidents"}
        subtitle={
          active
            ? "Open response work, ordered by detection time."
            : "Search and review the complete incident record."
        }
      />
      <Paper variant="outlined">
        <Stack direction={{ xs: "column", md: "row" }} gap={2} p={2}>
          <TextField
            size="small"
            label="Search incidents"
            value={filter.search}
            onChange={(e) => change("search", e.target.value)}
          />
          <TextField
            select
            size="small"
            label="Severity"
            value={filter.severity}
            onChange={(e) => change("severity", e.target.value)}
            sx={{ minWidth: 145 }}
          >
            <MenuItem value="">All severities</MenuItem>
            {["CRITICAL", "HIGH", "MEDIUM", "LOW"].map((s) => (
              <MenuItem key={s} value={s}>
                {s}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            select
            size="small"
            label="Status"
            value={filter.status}
            onChange={(e) => change("status", e.target.value)}
            sx={{ minWidth: 190 }}
          >
            <MenuItem value="">All statuses</MenuItem>
            {statuses
              .filter((s) => !active || !["RESOLVED", "CLOSED"].includes(s))
              .map((s) => (
                <MenuItem key={s} value={s}>
                  {s}
                </MenuItem>
              ))}
          </TextField>
          <TextField
            size="small"
            label="Environment"
            value={filter.environment}
            onChange={(e) => change("environment", e.target.value)}
          />
        </Stack>
        <ErrorBox error={q.error} />
        {q.isPending ? (
          <Loading />
        ) : (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    {[
                      ["incidentNumber", "Incident"],
                      ["title", "Title"],
                      ["severity", "Severity"],
                      ["status", "Status"],
                      ["", "Service"],
                      ["", "Environment"],
                      ["detectedAt", "Detected at"],
                      ["", "Assigned to"],
                      ["confidence", "AI confidence"],
                    ].map(([key, label]) => (
                      <TableCell key={label}>
                        {key ? (
                          <TableSortLabel
                            active={filter.sort === key}
                            direction={filter.direction as "asc" | "desc"}
                            onClick={() =>
                              setFilter((f) => ({
                                ...f,
                                sort: key,
                                direction:
                                  f.sort === key && f.direction === "desc"
                                    ? "asc"
                                    : "desc",
                              }))
                            }
                          >
                            {label}
                          </TableSortLabel>
                        ) : (
                          label
                        )}
                      </TableCell>
                    ))}
                  </TableRow>
                </TableHead>
                <TableBody>
                  {q.data?.content.map((i) => (
                    <TableRow hover key={i.id}>
                      <TableCell>
                        <Link component={RouterLink} to={"/incidents/" + i.id}>
                          {i.incidentNumber}
                        </Link>
                      </TableCell>
                      <TableCell sx={{ minWidth: 220 }}>{i.title}</TableCell>
                      <TableCell>
                        <Badge value={i.severity} />
                      </TableCell>
                      <TableCell>
                        <Badge value={i.status} />
                      </TableCell>
                      <TableCell>{i.service}</TableCell>
                      <TableCell>{i.environment}</TableCell>
                      <TableCell sx={{ whiteSpace: "nowrap" }}>
                        {date(i.detectedAt)}
                      </TableCell>
                      <TableCell>{i.assignedTo || "Unassigned"}</TableCell>
                      <TableCell>
                        <Confidence value={i.confidence} />
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            {!q.data?.content.length && (
              <Empty text="No incidents match these filters." />
            )}
            <Pager
              page={filter.page}
              total={q.data?.totalElements || 0}
              onChange={(page) => setFilter((f) => ({ ...f, page }))}
            />
          </>
        )}
      </Paper>
    </>
  );
}
