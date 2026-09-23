# Operations console

React, TypeScript, Vite, React Router, Axios, Material UI and TanStack Query. Requires Node 22.12+ (verified with Node 22.23.2).

```sh
cd frontend
npm ci
npm run dev
```

Open http://127.0.0.1:5173 and enter your configured backend account. The backend must be running on port 8080. Copy `.env.example` to `.env.local` to override the proxy/API URL. No credentials belong in Vite environment variables: all `VITE_*` values are public bundle configuration.

The development server proxies `/api` and `/actuator` to the backend. This preserves same-origin session-bound CSRF cookies. HTTP Basic credentials live only in memory and are cleared on sign-out/refresh. API requests are queued so CSRF acquisition and mutation remain atomic with the existing stateless Basic configuration. A long document generation request can delay background refreshes. Production authentication and deployment are intentionally deferred; use HTTPS outside local development.

```sh
npm test
npm run build
npx playwright install chromium
# Set these using your local account; the script contains no credentials.
export DEMO_USER='your-user'
read -s DEMO_PASSWORD
export DEMO_PASSWORD
node e2e/demo.mjs
```

The demo creates a labeled synthetic alert, uses the real UI for AI analysis, proposes a safe action, records human approval, waits for dry-run execution and verification, generates a postmortem, and captures audit/health screenshots under `docs/phase4-screenshots/`. It uses existing historical incident memory; run `scripts/phase3-demo.py` first if the database has no history. It adds records without deleting existing data. Default verification must be `simulated` for a deterministic successful demo. Ollama is required only for this optional live demo, not frontend unit tests.

Routes: `/`, `/incidents/active`, `/incidents`, `/incidents/:id`, `/approvals`, `/runbooks`, `/audit`, `/assistant`, `/health`.

The frontend runs alongside the existing Docker services via Vite. No frontend container or Compose changes are needed. For production static hosting, configure history fallback to `index.html` and a same-origin backend reverse proxy.
