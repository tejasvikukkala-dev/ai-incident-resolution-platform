import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Typography, Stack } from "@mui/material";
import { approvalsApi } from "../api/approvals";
import { ApprovalDecision } from "../components/ApprovalDecision";
import {
  PageTitle,
  Section,
  Badge,
  Confidence,
  Loading,
  ErrorBox,
  Empty,
  Pager,
  JsonView,
  date,
} from "../components/Common";
export default function Approvals() {
  const [page, setPage] = useState(0);
  const q = useQuery({
    queryKey: ["approvals", page],
    queryFn: () => approvalsApi.pending(page),
    refetchInterval: 10000,
  });
  return (
    <>
      <PageTitle
        title="Approvals"
        subtitle="Human review remains authoritative. Review the execution mode and bound target before approving."
      />
      <ErrorBox error={q.error} />
      {q.isPending ? (
        <Loading />
      ) : q.data?.content.length ? (
        q.data.content.map((a) => (
          <Section
            key={a.id}
            title={a.title}
            action={<ApprovalDecision approval={a} />}
          >
            <Link to={"/incidents/" + a.incidentId}>{a.incidentNumber}</Link>
            <Stack direction="row" gap={2} my={2}>
              <Badge value={a.riskLevel} />
              {a.source === "OPERATOR_INITIATED_LOCAL_TEST" ? <Typography>OPERATOR_INITIATED_LOCAL_TEST · AI confidence not applicable</Typography> : <Confidence value={a.confidence} />}
            </Stack>
            <Typography>
              {a.reason ||
                "Review the proposed action and rollback parameters."}
            </Typography>
            <Typography variant="caption">
              Requested {date(a.requestedAt)}
            </Typography>
            <JsonView value={a.steps} />
          </Section>
        ))
      ) : (
        <Empty text="No approvals are awaiting review." />
      )}
      {q.data && (
        <Pager page={page} total={q.data.totalElements} onChange={setPage} />
      )}
    </>
  );
}
