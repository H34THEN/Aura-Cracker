import { createRequire } from "module";
import { fileURLToPath } from "url";
import { dirname, join } from "path";

const require = createRequire(join(dirname(fileURLToPath(import.meta.url)), "../frontend/package.json"));
const { chromium } = require("playwright");

const BASE = "http://127.0.0.1:5173";
const views = [
  { label: "Today", button: "Today" },
  { label: "Habits", button: "Habits" },
  { label: "Nutrition", button: "Nutrition" },
  { label: "Fasting", button: "Fasting" },
  { label: "Weight", button: "Weight" },
  { label: "Workouts", button: "Workouts" },
  { label: "Appearance", button: "Appearance" },
];

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
await page.goto(BASE, { waitUntil: "networkidle", timeout: 30000 });

const results = [];
for (const view of views) {
  try {
    await page.getByRole("button", { name: view.button, exact: true }).click({ timeout: 8000 });
    await page.getByRole("heading", { name: view.label, exact: true }).first().waitFor({ timeout: 8000 });
    results.push({ view: view.label, ok: true });
  } catch (err) {
    results.push({ view: view.label, ok: false, error: String(err).split("\n")[0] });
  }
}

console.log(JSON.stringify(results, null, 2));
await browser.close();
