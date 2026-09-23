import { oidcEnabled } from "../oidc";
import { useState, type FormEvent } from "react";
import {
  Box,
  Paper,
  Typography,
  TextField,
  Button,
  Stack,
} from "@mui/material";
import { useAuth } from "../auth";
import { ErrorBox } from "../components/Common";
export default function Login() {
  const { signIn } = useAuth();
  const [user, setUser] = useState(""),
    [password, setPassword] = useState(""),
    [busy, setBusy] = useState(false),
    [error, setError] = useState<unknown>();
  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await signIn(user, password);
    } catch (e) {
      setError(e);
    } finally {
      setPassword("");
      setBusy(false);
    }
  }
  return (
    <Box
      sx={{
        minHeight: "100vh",
        display: "grid",
        placeItems: "center",
        bgcolor: "#142637",
        p: 3,
      }}
    >
      <Paper sx={{ p: 5, maxWidth: 440, width: "100%" }}>
        <Typography variant="overline" color="primary">
          INCIDENT RESOLUTION
        </Typography>
        <Typography variant="h4" mt={1}>
          Operations console
        </Typography>
        <Typography color="text.secondary" my={2}>
          {oidcEnabled ? "Sign in through your enterprise identity provider." : "Sign in with your backend account."}
        </Typography>
        <Stack component="form" onSubmit={submit} gap={2}>
          {!oidcEnabled && <><TextField
            label="Username"
            autoComplete="username"
            value={user}
            onChange={(e) => setUser(e.target.value)}
            required
          />
          <TextField
            label="Password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
          </>}
          <ErrorBox error={error || (window.location.search.includes("login=failed") ? new Error("Enterprise sign-in failed. Check account provisioning and token permissions.") : undefined)} />
          <Button
            type="submit"
            variant="contained"
            size="large"
            disabled={busy}
          >
            {busy ? "Signing in…" : oidcEnabled ? "Enterprise sign in" : "Sign in"}
          </Button>
        </Stack>
        <Typography
          variant="caption"
          color="text.secondary"
          display="block"
          mt={3}
        >
          Credentials stay in memory and are cleared when you sign out or
          refresh.
        </Typography>
      </Paper>
    </Box>
  );
}
