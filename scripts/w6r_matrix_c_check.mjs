import { createRequire } from "module";
import { join, dirname } from "path";
import { fileURLToPath } from "url";

const require = createRequire(join(dirname(fileURLToPath(import.meta.url)), "../frontend/package.json"));
const { chromium } = require("playwright");

const checks = [
  { view: "Habits", needle: "QA Offline Habit C" },
  { view: "Nutrition", needle: "QA Protein Brick" },
  { view: "Fasting", needle: "16:8" },
  { view: "Weight", needle: "88.6" },
  { view: "Workouts", needle: "QA Offline Strength Test" },
];

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
await page.goto("http://127.0.0.1:5173", { waitUntil: "networkidle", timeout: 30000 });

const results = [];
for (const check of checks) {
  try {
    await page.getByRole("button", { name: check.view, exact: true }).click({ timeout: 8000 });
    await page.waitForTimeout(2000);
    const body = await page.locator("body").innerText();
    results.push({ ...check, ok: body.includes(check.needle), snippet: body.slice(0, 300) });
  } catch (err) {
    results.push({ ...check, ok: false, error: String(err).split("\n")[0] });
  }
}

console.log(JSON.stringify(results, null, 2));
await browser.close();
