import { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { Button, TextField, Stack, Typography, Alert } from "@mui/material";
import { assistantApi } from "../api/assistant";
import {
  PageTitle,
  Section,
  Confidence,
  ErrorBox,
  JsonView,
  Loading,
} from "../components/Common";
export default function Assistant() {
  const [question, setQuestion] = useState(""),
    [incidentId, setIncidentId] = useState("");
  const m = useMutation({
    mutationFn: () => assistantApi.query(question, incidentId || undefined),
  });
  return (
    <>
      <PageTitle
        title="AI Assistant"
        subtitle="Explore stored RCA and semantic incident memory. Read-only operational guidance."
      />
      <Section title="Ask about an incident">
        <Alert severity="info" sx={{ mb: 2 }}>
          Answers retrieve stored analysis and RAG context. This assistant
          cannot execute actions or inspect live deployment changes.
        </Alert>
        <Stack gap={2}>
          <TextField
            label="Incident ID (optional)"
            value={incidentId}
            onChange={(e) => setIncidentId(e.target.value)}
          />
          <TextField
            multiline
            minRows={3}
            label="Your question"
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            inputProps={{ maxLength: 1000 }}
          />
          <Stack direction="row" gap={1} flexWrap="wrap">
            {[
              "Why is this incident happening?",
              "Have we seen this before?",
              "What should I check next?",
            ].map((q) => (
              <Button key={q} size="small" onClick={() => setQuestion(q)}>
                {q}
              </Button>
            ))}
          </Stack>
          <Button
            variant="contained"
            sx={{ alignSelf: "flex-start" }}
            disabled={!question.trim() || m.isPending}
            onClick={() => m.mutate()}
          >
            Ask assistant
          </Button>
        </Stack>
      </Section>
      <ErrorBox error={m.error} />
      {m.isPending && <Loading label="Retrieving incident evidence…" />}
      {m.data && (
        <>
          <Section title="Answer">
            <Typography sx={{ whiteSpace: "pre-wrap" }}>
              {m.data.answer}
            </Typography>
            <Stack mt={2}>
              <Confidence value={m.data.confidence} />
            </Stack>
          </Section>
          <Section title="Current incident evidence">
            <JsonView value={m.data.evidence} />
          </Section>
          <Section title="Historical context — supporting information">
            <JsonView value={m.data.relatedIncidents} />
          </Section>
        </>
      )}
    </>
  );
}
