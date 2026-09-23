import { chromium } from "playwright";
import fs from "node:fs/promises";
const user = process.env.DEMO_USER,
  password = process.env.DEMO_PASSWORD;
if (!user || !password) throw new Error("Set DEMO_USER and DEMO_PASSWORD");
const result = JSON.parse(
  await fs.readFile("../docs/phase5-demo/result.json", "utf8"),
);
const out = "../docs/phase5-screenshots";
await fs.mkdir(out, { recursive: true });
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1500, height: 1100 } });
const errors = [];
page.on("pageerror", (e) => errors.push(e.message));
try {
  await page.goto("http://127.0.0.1:5173");
  await page.getByLabel("Username").fill(user);
  await page.getByLabel(/Password/).fill(password);
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await page.getByText("Operations overview").waitFor();
  await page.screenshot({ path: out + "/dashboard.png", fullPage: true });
  await page.getByRole("link", { name: "All Incidents", exact: true }).click();
  await page.getByLabel("Search incidents").fill("incident-demo");
  await page.locator(`a[href="/incidents/${result.incidentId}"]`).click();
  await page
    .getByRole("heading", { name: "Operational evidence", exact: true })
    .waitFor();
  await page.getByRole("cell", { name: "prometheus", exact: true }).first().waitFor({ timeout: 60000 });
  await page.getByText(/DOWNSTREAM: incident-demo/).waitFor();
  await page.getByText("Recent deployment changes", { exact: true }).waitFor();
  await page.screenshot({
    path: out + "/incident-evidence.png",
    fullPage: true,
  });
  await page.getByRole("heading", { name: "Operational evidence", exact: true }).evaluate(el => el.scrollIntoView({ block: "start" }));
  await page.evaluate(() => window.scrollBy(0, -90));
  await page.screenshot({ path: out + "/incident-operational-panel.png" });
  await page.getByRole("link", { name: "System Health", exact: true }).click();
  await page
    .getByRole("link", { name: "Open local Grafana", exact: true })
    .waitFor();
  await page.screenshot({ path: out + "/health.png", fullPage: true });
  if (errors.length) throw new Error(errors.join(";"));
  const grafanaPassword = (
    await fs.readFile("../.local/observability/grafana-password", "utf8")
  ).trim();
  const g = await browser.newPage({ viewport: { width: 1600, height: 1100 } });
  const grafanaErrors = [];
  g.on("pageerror", e => grafanaErrors.push(e.message));
  await g.route("http://127.0.0.1:3000/**", (route) =>
    route.continue({
      headers: {
        ...route.request().headers(),
        Authorization:
          "Basic " + Buffer.from("admin:" + grafanaPassword).toString("base64"),
      },
    }),
  );
  for (const uid of ["application", "incident-platform"]) {
    await g.goto("http://127.0.0.1:3000/d/" + uid + "?from=now-30m&to=now");
    try {
      await g.getByText(uid === "application" ? "Request rate" : "Active incidents", { exact: true }).first().waitFor({ timeout: 60000 });
      await g.waitForLoadState("networkidle", { timeout: 10000 }).catch(() => {});
    } catch (error) {
      await fs.writeFile("../docs/phase5-demo/grafana-browser-diagnostic.txt", JSON.stringify({errors:grafanaErrors,body:await g.locator("body").innerText()},null,2));
      throw error;
    }
    await g.screenshot({
      path: out + "/grafana-" + uid + ".png",
      fullPage: false,
    });
    if (uid === "incident-platform") {
      await g.mouse.move(1200, 800);
      await g.mouse.wheel(0, 1400);
      await g.getByText("Kafka retries / DLT", { exact: true }).waitFor({ timeout: 15000 });
      await g.waitForLoadState("networkidle", { timeout: 10000 }).catch(() => {});
      await g.screenshot({ path: out + "/grafana-incident-platform-details.png" });
    }
  }
  const targets = await fetch("http://127.0.0.1:9090/api/v1/targets").then(r => r.json());
  if (targets.data.activeTargets.some(t => t.health !== "up")) throw new Error("Prometheus target down");
  const metricResponse = await fetch("http://127.0.0.1:9090/api/v1/query?query=" + encodeURIComponent('{__name__=~"platform_.*"}')).then(r => r.json());
  const metricNames = [...new Set(metricResponse.data.result.map(x => x.metric.__name__))].sort();
  for (const name of ["platform_incidents", "platform_ai_duration_seconds_count", "platform_remediation_duration_seconds_count", "platform_verification_duration_seconds_count"]) {
    if (!metricNames.includes(name)) throw new Error("Missing workflow metric: " + name);
  }
  const existing = JSON.parse(await fs.readFile("../docs/phase5-demo/infrastructure-verification.json", "utf8"));
  existing.customMetricNames = metricNames;
  existing.prometheusTargets = targets.data.activeTargets.map(t => [t.labels.job, t.health]);
  existing.browserChecks = "PASSED";
  await fs.writeFile("../docs/phase5-demo/infrastructure-verification.json", JSON.stringify(existing, null, 2));
  console.log(
    "Incident evidence, health/Grafana navigation, and Grafana screenshots captured. No application browser errors.",
  );
} finally {
  await browser.close();
}
