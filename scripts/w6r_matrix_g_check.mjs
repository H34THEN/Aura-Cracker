import { createRequire } from "module";
import { join, dirname } from "path";
import { fileURLToPath } from "url";

const require = createRequire(join(dirname(fileURLToPath(import.meta.url)), "../frontend/package.json"));
const { chromium } = require("playwright");

const ZIP = process.env.W6R_OURA_ZIP || "/tmp/w6r_synthetic_oura.zip";
const TARGET_DATE = process.env.W6R_OURA_DATE || "2026-08-27";

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
const apiCalls = [];
page.on("response", (res) => {
  if (res.url().includes("/api/")) {
    apiCalls.push({ url: res.url(), status: res.status(), ok: res.ok() });
  }
});

await page.goto("http://127.0.0.1:5173", { waitUntil: "networkidle", timeout: 30000 });

// Open settings panel (gear in sidebar)
await page.locator("button").filter({ has: page.locator("svg.lucide-settings") }).first().click();
await page.waitForTimeout(500);

const uploadRes = page.waitForResponse(
  (res) => res.url().includes("/api/ingest/zip") && res.request().method() === "POST",
  { timeout: 60000 },
);
await page.locator('input[type="file"]').setInputFiles(ZIP);
const ingest = await uploadRes;
const ingestBody = await ingest.json().catch(() => ({}));

await page.getByRole("button", { name: "Today", exact: true }).click();
// Navigate to synthetic Oura date (default selected date is usually today).
for (let i = 0; i < 14; i++) {
  const bodyNow = await page.locator("body").innerText();
  if (bodyNow.includes(TARGET_DATE.replace(/-/g, "/")) || bodyNow.includes("August 27")) break;
  const prev = page.locator("button").filter({ has: page.locator("svg.lucide-chevron-left") });
  if ((await prev.count()) === 0) break;
  await prev.first().click();
  await page.waitForTimeout(400);
}
await page.waitForTimeout(1500);

const body = await page.locator("body").innerText();
const checks = {
  ingestOk: ingest.ok(),
  ingestMessage: ingestBody.message || null,
  sleep86: /86/.test(body),
  readiness84: /84/.test(body),
  activity79: /79/.test(body),
  steps9876: /9[,\s]?876/.test(body),
};

// Repeat import idempotency
const uploadRes2 = page.waitForResponse(
  (res) => res.url().includes("/api/ingest/zip") && res.request().method() === "POST",
  { timeout: 60000 },
);
await page.locator('input[type="file"]').setInputFiles(ZIP);
const ingest2 = await uploadRes2;

console.log(
  JSON.stringify(
    {
      targetDate: TARGET_DATE,
      checks,
      repeatImportOk: ingest2.ok(),
      failedApiCalls: apiCalls.filter((c) => !c.ok),
    },
    null,
    2,
  ),
);

await browser.close();
