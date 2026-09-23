import { chromium, request } from "playwright";
import fs from "node:fs/promises";
const user = process.env.DEMO_USER,
  password = process.env.DEMO_PASSWORD;
if (!user || !password)
  throw new Error(
    "Set DEMO_USER and DEMO_PASSWORD to your local backend account.",
  );
const origin = process.env.FRONTEND_URL || "http://127.0.0.1:5173";
const api = await request.newContext({
  baseURL: process.env.BACKEND_URL || "http://127.0.0.1:8080",
  extraHTTPHeaders: {
    Authorization:
      "Basic " + Buffer.from(user + ":" + password).toString("base64"),
  },
});
async function call(method, path, data) {
  const headers = {};
  if (method !== "GET") {
    const r = await api.get("/api/v1/csrf");
    headers["X-CSRF-TOKEN"] = (await r.json()).token;
  }
  const r = await api.fetch("/api/v1" + path, {
    method,
    data,
    headers,
    timeout: 260000,
  });
  if (!r.ok())
    throw new Error(`${method} ${path}: ${r.status()} ${await r.text()}`);
  return r.json();
}
const stamp = Date.now();
let service = "kafka-consumer-ui-" + stamp;
let incident;
if (process.env.DEMO_INCIDENT_ID) {
  incident = await call("GET", "/incidents/" + process.env.DEMO_INCIDENT_ID);
  service = incident.service.name;
} else {
  await call("POST", "/alerts", {
    source: "phase4-ui-demo",
    externalId: String(stamp),
    service,
    environment: "dev",
    severity: "WARNING",
    message:
      "Kafka consumer lag is 5000 records and rising. Consumer capacity appears insufficient. Investigate consumer scaling; no deployment change evidence is available.",
    detectedAt: new Date().toISOString(),
    errorFamily: "consumer-capacity",
    correlationKey: service,
    metricName: "kafka_consumer_lag",
    metricValue: 5000,
    pod: "consumer-0",
    rawPayload: { demo: true, consumerCount: 1 },
  });
  for (let n = 0; n < 30; n++) {
    const p = await call("GET", "/operations/incidents?search=" + service);
    incident = p.content[0];
    if (incident) break;
    await new Promise((r) => setTimeout(r, 1000));
  }
}
if (!incident) throw new Error("Incident not correlated");
const browser = await chromium.launch({ headless: true });
const page = await browser.newPage({ viewport: { width: 1440, height: 1050 } });
const errors = [];
page.on("pageerror", (e) => errors.push(e.message));
const out = process.env.DEMO_OUTPUT || "../docs/phase4-screenshots";
await fs.mkdir(out, { recursive: true });
try {
  await page.goto(origin);
  await page.getByLabel("Username").fill(user);
  await page.getByLabel(/Password/).fill(password);
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await page.getByText("Operations overview").waitFor();
  console.log("Dashboard loaded");
  await page.screenshot({ path: out + "/dashboard.png", fullPage: true });
  await page
    .getByRole("link", { name: "Active Incidents", exact: true })
    .click();
  await page.getByLabel("Search incidents").fill(service);
  await page
    .getByRole("link", { name: incident.incidentNumber, exact: true })
    .click();
  await page.getByText("Incident summary", { exact: true }).waitFor();
  if (incident.status !== "ROOT_CAUSE_IDENTIFIED")
    await page
      .getByRole("button", { name: "Run AI Analysis", exact: true })
      .click();
  await page
    .getByRole("button", { name: "Propose remediation", exact: true })
    .waitFor({ timeout: 260000 });
  console.log("RCA completed");
  await page.screenshot({
    path: out + "/incident-analysis.png",
    fullPage: true,
  });
  await page
    .getByRole("button", { name: "Propose remediation", exact: true })
    .click();
  await page
    .getByLabel("Plan title")
    .fill("Review consumer capacity in dry run");
  await page.locator("#remediation-action").click();
  await page
    .getByRole("option", { name: "SCALE_DEPLOYMENT", exact: true })
    .click();
  await page.getByLabel("namespace", { exact: true }).fill("dev");
  await page.getByLabel("deployment", { exact: true }).fill("orders-consumer");
  await page.getByLabel("replicas", { exact: true }).fill("3");
  await page.locator("#remediation-risk").click();
  await page.getByRole("option", { name: "HIGH", exact: true }).click();
  await page
    .getByLabel("Expected result")
    .fill(
      "Simulate an approved action and evaluate the configured verification provider",
    );
  await page
    .getByRole("button", { name: "Submit for approval", exact: true })
    .click();
  await page
    .getByRole("button", { name: "Approve", exact: true })
    .waitFor({ timeout: 30000 });
  await page.screenshot({ path: out + "/approval.png", fullPage: true });
  await page.getByRole("button", { name: "Approve", exact: true }).click();
  await page
    .getByLabel("Decision comments")
    .fill(
      "Reviewed current evidence and historical context; approved for dry run only",
    );
  await page
    .getByRole("button", { name: "Confirm approval", exact: true })
    .click();
  await page
    .getByRole("button", { name: "Generate Postmortem", exact: true })
    .waitFor({ timeout: 60000 });
  await page.getByText("PASSED", { exact: true }).waitFor();
  await page
    .getByRole("button", { name: "Generate Postmortem", exact: true })
    .click();
  await page
    .getByText("executive Summary", { exact: true })
    .waitFor({ timeout: 260000 });
  console.log("Resolved and postmortem generated");
  await page.screenshot({
    path: out + "/incident-resolved.png",
    fullPage: true,
  });
  await page.getByRole("link", { name: "Audit", exact: true }).click();
  await page.getByLabel("Search audit").fill(incident.id);
  await page.getByText("incident.resolved", { exact: true }).first().waitFor();
  await page.screenshot({ path: out + "/audit.png", fullPage: true });
  await page.getByRole("link", { name: "System Health", exact: true }).click();
  await page.getByText(/AI model:/).waitFor();
  await page.screenshot({ path: out + "/health.png", fullPage: true });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.screenshot({ path: out + "/mobile-health.png", fullPage: true });
  const final = await call("GET", "/incidents/" + incident.id);
  const similar = await call("GET", "/incidents/" + incident.id + "/similar");
  const result = {
    incidentId: incident.id,
    incidentNumber: incident.incidentNumber,
    status: final.status,
    similarMatches: similar.length,
    timelineEntries: final.timeline.length,
    browserErrors: errors,
  };
  await fs.writeFile(out + "/result.json", JSON.stringify(result, null, 2));
  console.log(JSON.stringify(result, null, 2));
  if (errors.length) throw new Error("Browser errors: " + errors.join(";"));
} catch (error) {
  await page.screenshot({ path: out + "/failure.png", fullPage: true });
  console.error(await page.locator("body").innerText());
  throw error;
} finally {
  await browser.close();
  await api.dispose();
}
