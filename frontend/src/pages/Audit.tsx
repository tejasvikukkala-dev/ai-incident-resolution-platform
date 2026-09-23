import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  TextField,
  Stack,
  Table,
  TableHead,
  TableRow,
  TableCell,
  TableBody,
  TableContainer,
  Paper,
} from "@mui/material";
import { auditApi } from "../api/audit";
import {
  PageTitle,
  Loading,
  ErrorBox,
  Empty,
  Pager,
  date,
} from "../components/Common";
export default function Audit() {
  const [page, setPage] = useState(0),
    [f, setF] = useState({
      search: "",
      action: "",
      entity: "",
      from: "",
      to: "",
    });
  const q = useQuery({
    queryKey: ["audit", page, f],
    queryFn: () =>
      auditApi.list({
        ...f,
        page,
        from: f.from ? new Date(f.from).toISOString() : "",
        to: f.to ? new Date(f.to).toISOString() : "",
      }),
  });
  return (
    <>
      <PageTitle
        title="Audit trail"
        subtitle="Append-only records of operational actions and decisions."
      />
      <Stack direction="row" flexWrap="wrap" gap={2} mb={3}>
        {Object.entries(f).map(([k, v]) => (
          <TextField
            key={k}
            label={
              {
                search: "Search audit",
                action: "Action",
                entity: "Entity type",
                from: "From",
                to: "To",
              }[k]
            }
            type={k === "from" || k === "to" ? "datetime-local" : "text"}
            slotProps={{ inputLabel: { shrink: true } }}
            value={v}
            onChange={(e) => {
              setF({ ...f, [k]: e.target.value });
              setPage(0);
            }}
          />
        ))}
      </Stack>
      <ErrorBox error={q.error} />
      {q.isPending ? (
        <Loading />
      ) : (
        <>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  {[
                    "Timestamp",
                    "Source",
                    "Actor",
                    "Action",
                    "Entity type",
                    "Entity ID",
                    "Correlation ID",
                  ].map((v) => (
                    <TableCell key={v}>{v}</TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {q.data?.content.map((a) => (
                  <TableRow key={a.id}>
                    <TableCell>{date(a.timestamp)}</TableCell>
                    <TableCell>{a.metadata?.source || "—"}</TableCell>
                    <TableCell>{a.actor}</TableCell>
                    <TableCell>{a.action}</TableCell>
                    <TableCell>{a.entityType}</TableCell>
                    <TableCell sx={{ fontFamily: "monospace", fontSize: 11 }}>
                      {a.entityId}
                    </TableCell>
                    <TableCell sx={{ fontFamily: "monospace", fontSize: 11 }}>
                      {a.correlationId}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
          {!q.data?.content.length && <Empty />}
          {q.data && (
            <Pager
              page={page}
              total={q.data.totalElements}
              onChange={setPage}
            />
          )}
        </>
      )}
    </>
  );
}
