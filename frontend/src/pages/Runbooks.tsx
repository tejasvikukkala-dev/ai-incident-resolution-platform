import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Button,
  TextField,
  MenuItem,
  Stack,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  Typography,
} from "@mui/material";
import { runbooksApi } from "../api/runbooks";
import type { Runbook } from "../api/types";
import { useCan } from "../auth";
import {
  PageTitle,
  Section,
  Badge,
  Loading,
  ErrorBox,
  Empty,
  Pager,
  JsonView,
  DocumentView,
  date,
} from "../components/Common";
export default function Runbooks() {
  const [page, setPage] = useState(0),
    [status, setStatus] = useState(""),
    [search, setSearch] = useState(""),
    [review, setReview] = useState<{ book: Runbook; approve: boolean } | null>(
      null,
    ),
    [comments, setComments] = useState("");
  const can = useCan("ADMIN", "APPROVER"),
    client = useQueryClient();
  const q = useQuery({
    queryKey: ["runbooks", page, status, search],
    queryFn: () => runbooksApi.list({ page, status, search }),
  });
  const m = useMutation({
    mutationFn: () =>
      review!.approve
        ? runbooksApi.approve(review!.book.id)
        : runbooksApi.reject(review!.book.id, comments),
    onSuccess: () => {
      setReview(null);
      client.invalidateQueries({ queryKey: ["runbooks"] });
    },
  });
  return (
    <>
      <PageTitle
        title="Runbooks"
        subtitle="AI-generated drafts become trusted knowledge only after human approval."
      />
      <Stack direction="row" gap={2} mb={3}>
        <TextField
          label="Search runbooks"
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
        />
        <TextField
          select
          label="Status"
          value={status}
          sx={{ minWidth: 180 }}
          onChange={(e) => {
            setStatus(e.target.value);
            setPage(0);
          }}
        >
          {["", "DRAFT", "APPROVED", "REJECTED"].map((v) => (
            <MenuItem key={v} value={v}>
              {v || "All statuses"}
            </MenuItem>
          ))}
        </TextField>
      </Stack>
      <ErrorBox error={q.error} />
      {q.isPending ? (
        <Loading />
      ) : q.data?.content.length ? (
        q.data.content.map((b) => (
          <Section
            key={b.id}
            title={b.title}
            action={<Badge value={b.status} />}
          >
            <Typography variant="body2" color="text.secondary">
              {b.service} · AI / {b.generatedBy} · Created {date(b.createdAt)} ·
              Updated {date(b.updatedAt)}
            </Typography>
            <DocumentView value={b.content} />
            {b.reviewComments && (
              <Typography>Review: {b.reviewComments}</Typography>
            )}
            {b.status === "DRAFT" && can && (
              <Stack direction="row" gap={1}>
                <Button
                  onClick={() => {
                    setComments("");
                    setReview({ book: b, approve: true });
                  }}
                >
                  Approve draft
                </Button>
                <Button
                  color="error"
                  onClick={() => {
                    setComments("");
                    setReview({ book: b, approve: false });
                  }}
                >
                  Reject draft
                </Button>
              </Stack>
            )}
          </Section>
        ))
      ) : (
        <Empty />
      )}
      {q.data && (
        <Pager page={page} total={q.data.totalElements} onChange={setPage} />
      )}
      <Dialog
        open={!!review}
        onClose={() => !m.isPending && setReview(null)}
        fullWidth
      >
        <DialogTitle>
          {review?.approve ? "Approve" : "Reject"} runbook
        </DialogTitle>
        <DialogContent>
          <Typography mb={2}>
            Review all diagnostic and resolution steps before trusting this
            document.
          </Typography>
          {!review?.approve && (
            <TextField
              autoFocus
              fullWidth
              multiline
              label="Review comments"
              value={comments}
              onChange={(e) => setComments(e.target.value)}
            />
          )}
          <ErrorBox error={m.error} />
        </DialogContent>
        <DialogActions>
          <Button disabled={m.isPending} onClick={() => setReview(null)}>
            Cancel
          </Button>
          <Button
            disabled={m.isPending || (!review?.approve && !comments.trim())}
            onClick={() => m.mutate()}
          >
            Confirm {review?.approve ? "approval" : "rejection"}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
