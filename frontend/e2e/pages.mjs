import { chromium } from "playwright";
import fs from "node:fs/promises";
import assert from "node:assert/strict";
const user = process.env.DEMO_USER,
  password = process.env.DEMO_PASSWORD;
if (!user || !password) throw new Error("Set DEMO_USER and DEMO_PASSWORD");
const out = "../docs/phase4-screenshots",
  result = JSON.parse(await fs.readFile(out + "/result.json", "utf8"));
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1440, height: 1050 } });
const errors = [];
page.on("pageerror", (e) => errors.push(e.message));
try {
  await page.goto(process.env.FRONTEND_URL || "http://127.0.0.1:5173");
  await page.getByLabel("Username").fill(user);
  await page.getByLabel(/Password/).fill(password);
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await page.getByText("Operations overview").waitFor();
  for (const [nav, heading, file] of [
    ["All Incidents", "All incidents", "incidents"],
    ["Approvals", "Approvals", "approvals-page"],
    ["Runbooks", "Runbooks", "runbooks"],
  ]) {
    await page.getByRole("link", { name: nav, exact: true }).click();
    await page.getByRole("heading", { name: heading, exact: true }).waitFor();
    await page.getByRole("status").waitFor({ state: "hidden" });
    await page.screenshot({ path: out + "/" + file + ".png", fullPage: true });
  }
  await page.getByRole("link", { name: "AI Assistant", exact: true }).click();
  await page.getByLabel("Incident ID (optional)").fill(result.incidentId);
  await page
    .getByLabel("Your question")
    .fill("Why is this incident happening?");
  await page
    .getByRole("button", { name: "Ask assistant", exact: true })
    .click();
  await page
    .getByRole("heading", { name: "Answer", exact: true })
    .waitFor({ timeout: 60000 });
  await page.screenshot({ path: out + "/assistant.png", fullPage: true });
  await page.getByRole("link", { name: "System Health", exact: true }).click();
  await page.getByText(/AI model:/).waitFor();
  await page.setViewportSize({ width: 390, height: 844 });
  assert.equal(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
    true,
  );
  await page.getByRole("button", { name: "Open navigation" }).click();
  await page
    .getByRole("link", { name: "Dashboard", exact: true })
    .last()
    .click();
  await page.getByText("Operations overview").waitFor();
  await page.screenshot({
    path: out + "/mobile-dashboard.png",
    fullPage: true,
  });
  assert.equal(errors.length, 0);
  console.log(
    "All routes, grounded assistant, and mobile navigation passed; no browser errors.",
  );
} catch (e) {
  await page.screenshot({ path: out + "/pages-failure.png", fullPage: true });
  throw e;
} finally {
  await browser.close();
}
