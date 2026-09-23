import {
  Alert,
  Box,
  Chip,
  CircularProgress,
  Paper,
  Stack,
  Typography,
  TablePagination,
} from "@mui/material";
import { errorMessage } from "../api/http";
import type { ReactNode } from "react";
export const date = (v?: string | number) =>
  v ? new Date(v).toLocaleString() : "—";
export const human = (v: string) =>
  v.replaceAll("_", " ").replace(/([a-z])([A-Z])/g, "$1 $2");
export function Badge({ value }: { value?: string }) {
  const c: Record<string, string> = {
    CRITICAL: "#a8253d",
    HEALTHY: "#287359",
    BREACHED: "#a8253d",
    INSUFFICIENT_DATA: "#8c6021",
    DEGRADED: "#8c6021",
    UNKNOWN: "#566574",
    HIGH: "#a15c12",
    MEDIUM: "#8a6811",
    LOW: "#356b57",
    OPEN: "#2d6289",
    INVESTIGATING: "#7c641a",
    AI_ANALYZING: "#665395",
    ROOT_CAUSE_IDENTIFIED: "#376b78",
    AWAITING_APPROVAL: "#8c6021",
    REMEDIATING: "#446a9c",
    VERIFYING: "#286c73",
    RESOLVED: "#287359",
    FAILED: "#a8253d",
    CLOSED: "#566574",
    APPROVED: "#287359",
    REJECTED: "#a8253d",
    DRAFT: "#69798d",
    PASSED: "#287359",
    SUCCEEDED: "#287359",
    PENDING: "#8c6021",
    UP: "#287359",
    DOWN: "#a8253d",
  };
  const color = c[value || ""] || "#566574";
  return (
    <Chip
      size="small"
      label={human(value || "UNKNOWN")}
      sx={{
        color,
        bgcolor: color + "14",
        border: `1px solid ${color}30`,
        fontWeight: 700,
        fontSize: 11,
        letterSpacing: 0.35,
        borderRadius: 1,
      }}
    />
  );
}
export function Confidence({ value }: { value?: number | null }) {
  if (value == null)
    return (
      <Typography color="text.secondary" variant="body2">
        Not analyzed
      </Typography>
    );
  return (
    <Stack direction="row" gap={1} alignItems="center">
      <Badge value={value >= 0.8 ? "HIGH" : value >= 0.5 ? "MEDIUM" : "LOW"} />
      <Typography variant="body2">{Math.round(value * 100)}%</Typography>
    </Stack>
  );
}
export function Loading({ label = "Loading data…" }: { label?: string }) {
  return (
    <Stack direction="row" gap={2} p={4} alignItems="center" role="status">
      <CircularProgress size={20} />
      <Typography>{label}</Typography>
    </Stack>
  );
}
export function ErrorBox({ error }: { error: unknown }) {
  return error ? (
    <Alert severity="error" sx={{ my: 2 }}>
      {errorMessage(error)}
    </Alert>
  ) : null;
}
export function Empty({ text = "No records found." }: { text?: string }) {
  return (
    <Box
      sx={{
        p: 5,
        textAlign: "center",
        color: "text.secondary",
        border: "1px dashed #ccd5de",
        borderRadius: 2,
      }}
    >
      {text}
    </Box>
  );
}
export function Section({
  title,
  children,
  action,
}: {
  title: string;
  children: ReactNode;
  action?: ReactNode;
}) {
  return (
    <Paper variant="outlined" sx={{ p: 2.5, mb: 2.5 }}>
      <Stack
        direction="row"
        justifyContent="space-between"
        gap={2}
        alignItems="center"
        mb={2}
      >
        <Typography variant="h6">{title}</Typography>
        {action}
      </Stack>
      {children}
    </Paper>
  );
}
export function PageTitle({
  title,
  subtitle,
  action,
}: {
  title: string;
  subtitle: string;
  action?: ReactNode;
}) {
  return (
    <Stack
      direction={{ xs: "column", sm: "row" }}
      justifyContent="space-between"
      gap={2}
      mb={3}
    >
      <Box>
        <Typography variant="h4">{title}</Typography>
        <Typography color="text.secondary" mt={0.75}>
          {subtitle}
        </Typography>
      </Box>
      {action}
    </Stack>
  );
}
export function JsonView({ value }: { value: unknown }) {
  return (
    <Box
      component="pre"
      sx={{
        whiteSpace: "pre-wrap",
        overflowWrap: "anywhere",
        fontFamily: "monospace",
        fontSize: 12,
        lineHeight: 1.6,
        bgcolor: "#f3f6f8",
        p: 1.5,
        borderRadius: 1,
        maxHeight: 360,
        overflow: "auto",
      }}
    >
      {JSON.stringify(value, null, 2)}
    </Box>
  );
}
export function Pager({
  page,
  total,
  onChange,
}: {
  page: number;
  total: number;
  onChange: (n: number) => void;
}) {
  return (
    <TablePagination
      component="div"
      count={total}
      page={page}
      rowsPerPage={20}
      rowsPerPageOptions={[20]}
      onPageChange={(_, n) => onChange(n)}
    />
  );
}

export function DocumentView({ value }: { value: unknown }) {
  if (value == null)
    return <Typography color="text.secondary">Not recorded</Typography>;
  if (Array.isArray(value))
    return (
      <Stack gap={1}>
        {value.map((v, i) => (
          <Box key={i} sx={{ pl: 2, borderLeft: "2px solid #dce5ed" }}>
            <DocumentView value={v} />
          </Box>
        ))}
      </Stack>
    );
  if (typeof value === "object")
    return (
      <Stack gap={2}>
        {Object.entries(value as Record<string, unknown>).map(([k, v]) => (
          <Box key={k}>
            <Typography
              variant="subtitle2"
              sx={{ textTransform: "capitalize" }}
            >
              {human(k)}
            </Typography>
            <DocumentView value={v} />
          </Box>
        ))}
      </Stack>
    );
  return (
    <Typography
      variant="body2"
      sx={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}
    >
      {String(value)}
    </Typography>
  );
}
